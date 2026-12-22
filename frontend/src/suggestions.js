/** One group per product, oldest first, so new arrivals never move the item being reviewed. */
export function groupByProduct(pricing, reorder) {
  const all = [
    ...pricing.map((s) => ({ ...s, type: 'pricing' })),
    ...reorder.map((s) => ({ ...s, type: 'reorder' })),
  ].sort((a, b) => Date.parse(a.createdAt) - Date.parse(b.createdAt))
  const groups = new Map()
  for (const s of all) {
    if (!groups.has(s.productId)) groups.set(s.productId, [])
    groups.get(s.productId).push(s)
  }
  return [...groups]
}
