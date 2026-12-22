import { useCallback, useEffect, useRef, useState } from 'react'
import { api } from './api.js'
import { groupByProduct } from './suggestions.js'

const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' })
const TRIGGER = { INVENTORY_LOW: 'Low stock', DEMAND_SPIKE: 'Demand spike', MANUAL: 'Manual', INITIAL: 'Initial' }
const SOURCE = { AI: 'AI', RULE: 'Rule' }
const DIRECTION = { INCREASE: 'Increase', DECREASE: 'Decrease', HOLD: 'Hold' }
const STATUS = { ACTIVE: 'Active', PRICE_REVIEW_PENDING: 'Price review pending', OUT_OF_STOCK: 'Out of stock' }
const CATEGORY = { ELECTRONICS: 'Electronics', APPAREL: 'Apparel', HOME: 'Home' }

export default function App() {
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState({})
  const [notice, setNotice] = useState(null)
  const started = useRef(0)
  const settled = useRef(0)
  const heading = useRef(null)

  const load = useCallback(async () => {
    const n = ++started.current
    let next, failure
    try {
      const [products, pricing, reorder, config] = await Promise.all([
        api('/products'),
        api('/pricing-suggestions?status=PENDING'),
        api('/reorder-suggestions?status=PENDING'),
        api('/config/strategy'),
      ])
      next = { products, pricing, reorder, strategy: config.strategy, at: new Date() }
    } catch (e) {
      failure = e.message
    }
    if (n < settled.current) return // a newer load already answered
    settled.current = n
    if (next) setData(next)
    setError(failure ?? null)
  }, [])

  useEffect(() => {
    load()
    const timer = setInterval(load, 3000)
    return () => clearInterval(timer)
  }, [load])

  /** Runs one write, reports it, and keeps its buttons disabled until fresh data is in. Returns true on success. */
  async function run(key, label, request) {
    setBusy((b) => ({ ...b, [key]: true }))
    let ok = true
    try {
      await request()
      setNotice({ text: `${label}: done.` })
    } catch (e) {
      ok = false
      setNotice({
        error: true,
        text: e.status === 409
          ? `${label} was not applied because of a conflict: ${e.message}. The data has been refreshed.`
          : `${label} failed: ${e.message}.`,
      })
    }
    await load()
    setBusy((b) => ({ ...b, [key]: false }))
    return ok
  }

  async function retry() {
    setBusy((b) => ({ ...b, retry: true }))
    await load()
    setBusy((b) => ({ ...b, retry: false }))
  }

  async function decide(s, status, label) {
    const ok = await run(`${s.type}-${s.id}`, label, () => api(`/${s.type}-suggestions/${s.id}`, 'PATCH', { status }))
    if (ok) heading.current?.focus({ preventScroll: true }) // the clicked button is gone
  }

  const retryButton = <button onClick={retry} disabled={busy.retry}>Retry</button>
  const groups = data && groupByProduct(data.pricing, data.reorder)

  return (
    <>
      <header className="topbar">
        <h1>StockPulse</h1>
        <div className="switch" role="group" aria-label="Suggestion strategy">
          <span>Strategy</span>
          {['rule', 'ai'].map((s) => (
            <button
              key={s}
              aria-pressed={data?.strategy === s}
              disabled={!data || busy.strategy}
              onClick={() => data.strategy !== s &&
                run('strategy', `Switch strategy to ${SOURCE[s.toUpperCase()]}`, () => api('/config/strategy', 'PUT', { strategy: s }))}
            >
              {SOURCE[s.toUpperCase()]}
            </button>
          ))}
        </div>
        <span className="updated">Last updated {data ? data.at.toLocaleTimeString() : 'never'}</span>
      </header>

      <main>
        {!data && !error && <p className="state" role="status">Loading products and suggestions…</p>}
        {!data && error && <div className="state" role="alert"><p>Could not load the console. {error}.</p>{retryButton}</div>}
        {data && error && (
          <div className="stale" role="alert">
            <span>Out of date: showing data from {data.at.toLocaleTimeString()}. {error}.</span>{retryButton}
          </div>
        )}

        {data && (
          <>
            <section aria-labelledby="pending">
              <h2 id="pending" ref={heading} tabIndex={-1}>
                Pending suggestions <span className="muted">{data.pricing.length + data.reorder.length}</span>
              </h2>
              {groups.length === 0 && <p className="state">No suggestions waiting. Simulate a sale to trigger one.</p>}
              {groups.map(([productId, items]) => {
                const product = data.products.find((p) => p.id === productId)
                const name = product?.name ?? productId
                return (
                  <article className="card" key={productId}>
                    <h3>{name} <span className="muted">{productId}</span></h3>
                    {items.map((s) => (
                      <Suggestion
                        key={`${s.type}-${s.id}`}
                        s={s}
                        name={name}
                        product={product}
                        busy={busy[`${s.type}-${s.id}`]}
                        decide={decide}
                      />
                    ))}
                  </article>
                )
              })}
            </section>

            <section aria-labelledby="products">
              <h2 id="products">Products <span className="muted">{data.products.length}</span></h2>
              <div className="scroll" role="region" aria-labelledby="products" tabIndex={0}>
                <table>
                  <thead>
                    <tr>
                      <th>Product</th><th>Category</th><th className="num">Stock / threshold</th><th className="num">Price</th>
                      <th className="num">Demand velocity</th><th>Status</th><th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.products.map((p) => <ProductRow key={p.id} p={p} busy={busy[p.id]} run={run} />)}
                  </tbody>
                </table>
              </div>
            </section>
          </>
        )}
      </main>

      <div className="notices" role="status">
        {notice && (
          <div className={notice.error ? 'notice error' : 'notice'}>
            <span>{notice.text}</span><button onClick={() => setNotice(null)}>Dismiss</button>
          </div>
        )}
      </div>
    </>
  )
}

function Suggestion({ s, name, product, busy, decide }) {
  const isPrice = s.type === 'pricing'
  const what = isPrice ? 'price' : 'reorder'
  const change = isPrice && ((s.recommendedPrice - s.currentPrice) / s.currentPrice) * 100
  // The suggestion holds the values it was based on; the product may have moved since.
  const now = product && (isPrice
    ? product.currentPrice !== s.currentPrice && `Price is now ${usd.format(product.currentPrice)}`
    : product.stockLevel !== s.currentStock && `Stock is now ${product.stockLevel}`)
  const button = (status, verb, className) => (
    <button
      className={className}
      disabled={busy}
      aria-label={`${verb} ${what} for ${name}`}
      onClick={() => decide(s, status, `${verb} ${what} for ${name}`)}
    >
      {verb}
    </button>
  )

  return (
    <div className="suggestion">
      <div>
        <h4>{isPrice ? 'Price' : 'Reorder'}</h4>
        <span className="badge">{TRIGGER[s.triggerReason] ?? s.triggerReason}</span>{' '}
        <span className="badge">{SOURCE[s.source] ?? s.source}</span>
      </div>
      <div>
        <p className="values">
          {isPrice
            ? <>{usd.format(s.currentPrice)} <span aria-label="to">→</span> <strong>{usd.format(s.recommendedPrice)}</strong></>
            : <>{s.currentStock} in stock <span aria-label="to">→</span> <strong>order {s.recommendedQuantity}</strong></>}
        </p>
        <p>
          {isPrice
            ? `${DIRECTION[s.direction] ?? s.direction}${change ? ` ${change > 0 ? '+' : ''}${change.toFixed(1)}%` : ''}`
            : `Increase stock, ${s.leadTimeDays} day lead time`}
        </p>
        {now && <p className="warn">{now}</p>}
      </div>
      <div>
        <p><strong>{Math.round(s.confidence * 100)}%</strong> confidence</p>
        <p className="reasoning">{s.reasoning}</p>
      </div>
      <div className="actions">
        {button('ACCEPTED', 'Accept', 'primary')}
        {button('REJECTED', 'Reject')}
      </div>
    </div>
  )
}

function ProductRow({ p, busy, run }) {
  const post = (label, path, body) => run(p.id, `${label} for ${p.name}`, () => api(`/products/${p.id}/${path}`, 'POST', body))

  function sell(e) {
    e.preventDefault()
    const quantity = e.target.quantity.valueAsNumber
    post(`Simulate sale of ${quantity}`, 'orders', { quantity })
  }

  async function setStock(e) {
    e.preventDefault()
    const form = e.target
    const stockLevel = form.stock.valueAsNumber
    const ok = await run(p.id, `Set stock to ${stockLevel} for ${p.name}`, () => api(`/products/${p.id}/stock`, 'PATCH', { stockLevel }))
    if (ok) form.reset()
  }

  return (
    <tr aria-busy={!!busy}>
      <th scope="row">{p.name}<small>{p.id}{busy && ' · Working…'}</small></th>
      <td>{CATEGORY[p.category] ?? p.category}</td>
      <td className="num">
        {p.stockLevel} / {p.reorderThreshold}
        {p.stockLevel < p.reorderThreshold && <small className="warn">Below threshold</small>}
      </td>
      <td className="num">{usd.format(p.currentPrice)}</td>
      <td className="num">{p.demandVelocity}</td>
      <td>{STATUS[p.status] ?? p.status}</td>
      <td>
        <div className="actions">
          <form onSubmit={sell}>
            <input name="quantity" type="number" min="1" max="1000000" required defaultValue="1" aria-label={`Sale quantity for ${p.name}`} />
            <button disabled={busy}>Simulate sale</button>
          </form>
          <form onSubmit={setStock}>
            <input name="stock" type="number" min="0" max="1000000" required aria-label={`New stock level for ${p.name}`} />
            <button disabled={busy}>Set stock</button>
          </form>
          <button disabled={busy} onClick={() => post('Suggest price', 'suggest-pricing')}>Suggest price</button>
          <button disabled={busy} onClick={() => post('Suggest reorder', 'suggest-reorder')}>Suggest reorder</button>
        </div>
      </td>
    </tr>
  )
}
