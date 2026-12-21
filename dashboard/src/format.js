/** Formatting and shaping helpers kept free of React so they can be unit tested. */

export function formatInr(value) {
  return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 0 })
    .format(Number(value) || 0)
}

export const STATUS_LABELS = {
  AUTO_APPROVED: 'Auto-approved',
  NEEDS_REVIEW: 'Needs review',
  APPROVED: 'Approved by reviewer',
  REJECTED: 'Rejected',
}

/** {"AUTO_APPROVED": 9, ...} -> [{name: "Auto-approved", value: 9}, ...] */
export function statusChartData(byStatus = {}) {
  return Object.keys(STATUS_LABELS).map((key) => ({ key, name: STATUS_LABELS[key], value: byStatus[key] ?? 0 }))
}

/** {"Chennai": 110500, ...} -> sorted by spend, highest first */
export function siteChartData(spendBySite = {}) {
  return Object.entries(spendBySite)
    .map(([site, spend]) => ({ site, spend: Number(spend) }))
    .sort((a, b) => b.spend - a.spend)
}
