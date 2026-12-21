import { useEffect, useState } from 'react'
import { searchProducts, type SearchParams, type SearchResult } from '../api/products'

export type SearchState =
  | { status: 'loading'; data?: SearchResult }
  | { status: 'success'; data: SearchResult }
  | { status: 'error'; error: string; data?: SearchResult }

/**
 * Fetches one page of results whenever the params change.
 *
 * Every run aborts the previous request and marks it stale, so a slow older response can never
 * overwrite the results or the loading flag of a newer search. The previous data is kept while
 * loading so the table does not flash empty between pages.
 */
export function useProductSearch(params: SearchParams): SearchState {
  const [state, setState] = useState<SearchState>({ status: 'loading' })
  const { q, category, page, size } = params

  useEffect(() => {
    const controller = new AbortController()
    let stale = false
    setState((prev) => ({ status: 'loading', data: prev.data }))

    searchProducts({ q, category, page, size }, controller.signal)
      .then((data) => {
        if (!stale) setState({ status: 'success', data })
      })
      .catch((err: unknown) => {
        if (stale || controller.signal.aborted) return
        const message = err instanceof Error ? err.message : 'Search failed'
        setState((prev) => ({ status: 'error', error: message, data: prev.data }))
      })

    return () => {
      stale = true
      controller.abort()
    }
  }, [q, category, page, size])

  return state
}
