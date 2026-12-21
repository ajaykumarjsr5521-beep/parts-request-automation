import { useCallback, useEffect, useState } from 'react'
import { Bar, BarChart, CartesianGrid, Cell, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis, Legend } from 'recharts'
import { getRequests, getSummary, reviewRequest } from './api.js'
import { formatInr, siteChartData, statusChartData, STATUS_LABELS } from './format.js'

const STATUS_COLOURS = { AUTO_APPROVED: '#2e7d32', NEEDS_REVIEW: '#ed6c02', APPROVED: '#1565c0', REJECTED: '#c62828' }

function Kpi({ label, value }) {
  return (
    <div className="kpi">
      <div className="kpi-value">{value}</div>
      <div className="kpi-label">{label}</div>
    </div>
  )
}

function ReviewQueue({ requests, onDecide }) {
  const [comments, setComments] = useState({})
  if (requests.length === 0) return <p className="muted">Nothing is waiting for review.</p>
  return (
    <table>
      <thead>
        <tr><th>Part</th><th>Site</th><th>Qty</th><th>Total</th><th>Why it was held</th><th>Comment</th><th></th></tr>
      </thead>
      <tbody>
        {requests.map((r) => (
          <tr key={r.id}>
            <td>{r.partNumber}<div className="muted">{r.description}</div></td>
            <td>{r.site}</td>
            <td>{r.quantity}</td>
            <td>{formatInr(r.total)}</td>
            <td className="reason">{r.decisionNote}</td>
            <td><input value={comments[r.id] || ''} placeholder="Comment"
                       onChange={(e) => setComments({ ...comments, [r.id]: e.target.value })} /></td>
            <td className="actions">
              <button onClick={() => onDecide(r.id, 'APPROVED', comments[r.id])}>Approve</button>
              <button className="danger" onClick={() => onDecide(r.id, 'REJECTED', comments[r.id])}>Reject</button>
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}

export default function App() {
  const [summary, setSummary] = useState(null)
  const [held, setHeld] = useState([])
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    try {
      const [s, h] = await Promise.all([getSummary(), getRequests('NEEDS_REVIEW')])
      setSummary(s)
      setHeld(h)
      setError('')
    } catch (e) {
      setError(`Could not reach the API: ${e.message}`)
    }
  }, [])

  useEffect(() => { load() }, [load])

  const decide = async (id, status, comment) => {
    try {
      await reviewRequest(id, status, 'Planner', comment)
      await load()
    } catch (e) {
      setError(e.message)
    }
  }

  return (
    <main>
      <header>
        <h1>Parts Request Automation</h1>
        <button onClick={load}>Refresh</button>
      </header>
      {error && <p className="error">{error}</p>}
      {summary && (
        <>
          <section className="kpis">
            <Kpi label="Requests" value={summary.totalRequests} />
            <Kpi label="Handled automatically" value={`${summary.automationRatePercent}%`} />
            <Kpi label="Waiting for review" value={summary.byStatus.NEEDS_REVIEW} />
            <Kpi label="Approved spend" value={formatInr(Object.values(summary.spendBySite).reduce((a, b) => a + Number(b), 0))} />
          </section>
          <section className="charts">
            <div className="card">
              <h2>Requests by status</h2>
              <ResponsiveContainer width="100%" height={260}>
                <PieChart>
                  <Pie data={statusChartData(summary.byStatus)} dataKey="value" nameKey="name" innerRadius={55} outerRadius={95}>
                    {statusChartData(summary.byStatus).map((d) => <Cell key={d.key} fill={STATUS_COLOURS[d.key]} />)}
                  </Pie>
                  <Tooltip /><Legend />
                </PieChart>
              </ResponsiveContainer>
            </div>
            <div className="card">
              <h2>Spend by site</h2>
              <ResponsiveContainer width="100%" height={260}>
                <BarChart data={siteChartData(summary.spendBySite)}>
                  <CartesianGrid strokeDasharray="3 3" />
                  <XAxis dataKey="site" /><YAxis tickFormatter={(v) => `${v / 1000}k`} />
                  <Tooltip formatter={(v) => formatInr(v)} />
                  <Bar dataKey="spend" fill="#1565c0" />
                </BarChart>
              </ResponsiveContainer>
            </div>
            <div className="card">
              <h2>Most requested parts</h2>
              <ResponsiveContainer width="100%" height={260}>
                <BarChart data={summary.topParts} layout="vertical" margin={{ left: 40 }}>
                  <XAxis type="number" /><YAxis type="category" dataKey="partNumber" width={100} />
                  <Tooltip /><Bar dataKey="quantity" fill="#2e7d32" />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </section>
          <section className="card">
            <h2>Review queue ({STATUS_LABELS.NEEDS_REVIEW})</h2>
            <ReviewQueue requests={held} onDecide={decide} />
          </section>
        </>
      )}
    </main>
  )
}
