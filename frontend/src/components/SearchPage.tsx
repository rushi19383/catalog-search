import { useState } from 'react'
import { CATEGORIES, formatPrice, type Category } from '../api/products'
import { useDebouncedValue } from '../hooks/useDebouncedValue'
import { useProductSearch } from '../hooks/useProductSearch'

export const DEBOUNCE_MS = 300
export const PAGE_SIZE = 20
/** The API rejects page > 1000, so deep paging stops there (narrow the search instead). */
export const MAX_PAGE = 1000

export function SearchPage() {
  const [input, setInput] = useState('')
  const [category, setCategory] = useState<Category | ''>('')
  const [page, setPage] = useState(0)
  const q = useDebouncedValue(input, DEBOUNCE_MS)

  const state = useProductSearch({ q, category, page, size: PAGE_SIZE })
  const data = state.data
  const loading = state.status === 'loading'

  return (
    <main className="container py-4" style={{ maxWidth: 960 }}>
      <h1 className="h3 mb-4">Product search</h1>

      <form className="row g-3 mb-3" role="search" onSubmit={(e) => e.preventDefault()}>
        <div className="col-12 col-md-8">
          <label htmlFor="search-q" className="form-label">Product name starts with</label>
          <input
            id="search-q"
            type="search"
            className="form-control"
            placeholder="e.g. alpha"
            maxLength={80}
            autoComplete="off"
            value={input}
            onChange={(e) => {
              setInput(e.target.value)
              setPage(0)
            }}
          />
        </div>
        <div className="col-12 col-md-4">
          <label htmlFor="search-category" className="form-label">Category</label>
          <select
            id="search-category"
            className="form-select"
            value={category}
            onChange={(e) => {
              setCategory(e.target.value as Category | '')
              setPage(0)
            }}
          >
            <option value="">All categories</option>
            {CATEGORIES.map((c) => (
              <option key={c} value={c}>{c.charAt(0) + c.slice(1).toLowerCase()}</option>
            ))}
          </select>
        </div>
      </form>

      <div role="status" aria-live="polite" className="mb-2 text-body-secondary d-flex align-items-center gap-2">
        {loading && <span className="spinner-border spinner-border-sm" aria-hidden="true" />}
        {loading ? 'Searching…' : data && `${data.total.toLocaleString('en-US')} ${data.total === 1 ? 'result' : 'results'}`}
      </div>

      {state.status === 'error' && (
        <div className="alert alert-danger" role="alert">
          {state.error}
        </div>
      )}

      {state.status === 'success' && data!.total === 0 && (
        <div className="alert alert-secondary">No products match your search.</div>
      )}

      {data && data.items.length > 0 && (
        <div className="table-responsive">
          <table className="table table-striped align-middle" aria-busy={loading}>
            <caption className="visually-hidden">Search results</caption>
            <thead>
              <tr>
                <th scope="col">Name</th>
                <th scope="col">Category</th>
                <th scope="col" className="text-end">Price</th>
                <th scope="col" className="d-none d-sm-table-cell">ID</th>
              </tr>
            </thead>
            <tbody>
              {data.items.map((p) => (
                <tr key={p.id}>
                  <td>{p.name}</td>
                  <td>{p.category}</td>
                  <td className="text-end">{formatPrice(p.priceCents)}</td>
                  <td className="d-none d-sm-table-cell text-body-secondary"><code>{p.id}</code></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {data && data.totalPages > 0 && (
        <nav aria-label="Search result pages" className="d-flex justify-content-between align-items-center">
          <button type="button" className="btn btn-outline-primary"
            disabled={page === 0 || loading} onClick={() => setPage((p) => p - 1)}>
            Previous
          </button>
          <span>Page {page + 1} of {data.totalPages.toLocaleString('en-US')}</span>
          <button type="button" className="btn btn-outline-primary"
            disabled={page + 1 >= data.totalPages || page >= MAX_PAGE || loading} onClick={() => setPage((p) => p + 1)}>
            Next
          </button>
        </nav>
      )}
    </main>
  )
}
