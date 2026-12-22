import test from 'node:test'
import assert from 'node:assert/strict'
import { groupByProduct } from './suggestions.js'

test('groups both suggestion types by product, oldest first', () => {
  const groups = groupByProduct(
    [
      { id: 2, productId: 'B', createdAt: '2026-01-01T00:00:03Z' },
      { id: 1, productId: 'A', createdAt: '2026-01-01T00:00:01Z' },
    ],
    [{ id: 1, productId: 'A', createdAt: '2026-01-01T00:00:02.5Z' }],
  )
  assert.deepEqual(
    groups.map(([id, items]) => [id, items.map((s) => `${s.type}-${s.id}`)]),
    [['A', ['pricing-1', 'reorder-1']], ['B', ['pricing-2']]],
  )
})
