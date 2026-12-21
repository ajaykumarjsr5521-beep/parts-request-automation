const BASE = import.meta.env.VITE_API_URL || 'http://localhost:8080'

async function call(path, options = {}) {
  const response = await fetch(BASE + path, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  })
  const body = await response.json()
  if (!response.ok) throw new Error(body.error || `Request failed (${response.status})`)
  return body
}

export const getSummary = () => call('/api/dashboard/summary')
export const getRequests = (status) => call('/api/requests' + (status ? `?status=${status}` : ''))
export const reviewRequest = (id, status, reviewer, comment) =>
  call(`/api/requests/${id}/review`, { method: 'PATCH', body: JSON.stringify({ status, reviewer, comment }) })
