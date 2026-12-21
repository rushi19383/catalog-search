export const CATEGORIES = ['TOOLS', 'OFFICE', 'ELECTRONICS'] as const
export type Category = (typeof CATEGORIES)[number]

export interface Product {
  id: string
  name: string
  category: Category
  priceCents: number
}

export interface SearchResult {
  items: Product[]
  page: number
  size: number
  total: number
  totalPages: number
}

export interface SearchParams {
  q: string
  category: Category | ''
  page: number
  size: number
}

export class ApiError extends Error {
  readonly status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

export async function searchProducts(params: SearchParams, signal?: AbortSignal): Promise<SearchResult> {
  const query = new URLSearchParams({
    q: params.q,
    category: params.category,
    page: String(params.page),
    size: String(params.size),
  })
  const response = await fetch(`/api/products/search?${query}`, { signal })
  if (!response.ok) {
    // The API answers errors with RFC 7807 problem details; fall back to a generic message.
    const body = await response.json().catch(() => null)
    throw new ApiError(response.status, body?.detail ?? `Search failed (HTTP ${response.status})`)
  }
  return response.json()
}

const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' })

export function formatPrice(priceCents: number): string {
  return usd.format(priceCents / 100)
}
