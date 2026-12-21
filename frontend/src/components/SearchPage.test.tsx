import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { SearchPage } from './SearchPage'
import type { Product, SearchResult } from '../api/products'

const drill: Product = { id: 'FIX-001', name: 'Alpha Drill', category: 'TOOLS', priceCents: 10000 }
const driver: Product = { id: 'FIX-003', name: 'Alpha Driver', category: 'TOOLS', priceCents: 8500 }
const notebook: Product = { id: 'FIX-007', name: 'Alpha Notebook', category: 'OFFICE', priceCents: 499 }

function page(items: Product[], total = items.length, pageNo = 0, size = 20): SearchResult {
  return { items, page: pageNo, size, total, totalPages: total === 0 ? 0 : Math.ceil(total / size) }
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

/** fetch mock that routes on the query string and records every request URL. */
let handler: (params: URLSearchParams, signal?: AbortSignal) => Promise<Response>
const calls: URLSearchParams[] = []

beforeEach(() => {
  calls.length = 0
  vi.stubGlobal('fetch', vi.fn((url: string, init?: RequestInit) => {
    const params = new URL(url, 'http://localhost').searchParams
    calls.push(params)
    return handler(params, init?.signal ?? undefined)
  }))
})

afterEach(() => vi.unstubAllGlobals())

describe('SearchPage', () => {
  it('shows results with USD prices and a total count', async () => {
    handler = async () => json(page([drill, notebook], 2))
    render(<SearchPage />)

    const table = await screen.findByRole('table')
    expect(within(table).getByText('Alpha Drill')).toBeInTheDocument()
    expect(within(table).getByText('$100.00')).toBeInTheDocument()
    expect(within(table).getByText('$4.99')).toBeInTheDocument()
    expect(screen.getByRole('status')).toHaveTextContent('2 results')
  })

  it('debounces typing into a single request for the final value', async () => {
    handler = async (p) => json(page(p.get('q') === 'alpha' ? [drill] : []))
    const user = userEvent.setup()
    render(<SearchPage />)
    await waitFor(() => expect(calls).toHaveLength(1)) // initial blank search

    await user.type(screen.getByLabelText('Product name starts with'), 'alpha')

    await screen.findByText('Alpha Drill')
    const queries = calls.map((c) => c.get('q'))
    expect(queries).toEqual(['', 'alpha'])
  })

  it('ignores a slow stale response that arrives after a newer one', async () => {
    let releaseStale!: () => void
    handler = (p, signal) => {
      if (p.get('q') === 'al') {
        // Older request: resolves late, and ignores abort to simulate a response already in flight.
        return new Promise((resolve) => {
          releaseStale = () => resolve(json(page([notebook], 1)))
          void signal
        })
      }
      if (p.get('q') === 'alpha d') return Promise.resolve(json(page([drill, driver], 2)))
      return Promise.resolve(json(page([])))
    }
    const user = userEvent.setup()
    render(<SearchPage />)
    const input = screen.getByLabelText('Product name starts with')

    await user.type(input, 'al')
    await waitFor(() => expect(calls.map((c) => c.get('q'))).toContain('al'))
    await user.type(input, 'pha d')
    await screen.findByText('Alpha Driver')

    releaseStale()
    await new Promise((r) => setTimeout(r, 50))

    expect(screen.queryByText('Alpha Notebook')).not.toBeInTheDocument()
    expect(screen.getByText('Alpha Driver')).toBeInTheDocument()
    expect(screen.getByRole('status')).toHaveTextContent('2 results')
  })

  it('pages with Next/Previous and resets to the first page when the filter changes', async () => {
    handler = async (p) => {
      const n = Number(p.get('page'))
      return json(page([{ ...drill, id: `ID-${n}`, name: `Item page ${n}` }], 45, n))
    }
    const user = userEvent.setup()
    render(<SearchPage />)

    await screen.findByText('Item page 0')
    expect(screen.getByText('Page 1 of 3')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Previous' })).toBeDisabled()

    await user.click(screen.getByRole('button', { name: 'Next' }))
    await screen.findByText('Item page 1')
    expect(screen.getByText('Page 2 of 3')).toBeInTheDocument()

    await user.selectOptions(screen.getByLabelText('Category'), 'TOOLS')
    await screen.findByText('Item page 0')
    const last = calls.at(-1)!
    expect(last.get('category')).toBe('TOOLS')
    expect(last.get('page')).toBe('0')
  })

  it('shows an empty state when nothing matches', async () => {
    handler = async () => json(page([]))
    render(<SearchPage />)

    expect(await screen.findByText('No products match your search.')).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('shows the API error message when the search fails', async () => {
    handler = async () => json({ title: 'Invalid search parameter', detail: 'size must be between 1 and 100' }, 400)
    render(<SearchPage />)

    expect(await screen.findByRole('alert')).toHaveTextContent('size must be between 1 and 100')
  })

  it('shows a generic error when the server is unreachable', async () => {
    handler = async () => { throw new TypeError('Failed to fetch') }
    render(<SearchPage />)

    expect(await screen.findByRole('alert')).toHaveTextContent('Failed to fetch')
  })
})
