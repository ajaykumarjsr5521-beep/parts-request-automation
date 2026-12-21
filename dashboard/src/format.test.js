import { describe, expect, it } from 'vitest'
import { formatInr, siteChartData, statusChartData } from './format.js'

describe('dashboard helpers', () => {
  it('formats rupees with Indian grouping', () => {
    expect(formatInr(110500)).toBe('₹1,10,500')
    expect(formatInr('bad')).toBe('₹0')
  })

  it('fills every status, including ones with no requests', () => {
    const data = statusChartData({ AUTO_APPROVED: 9, NEEDS_REVIEW: 3 })
    expect(data).toHaveLength(4)
    expect(data.find((d) => d.key === 'REJECTED').value).toBe(0)
  })

  it('sorts sites by spend, highest first', () => {
    const data = siteChartData({ Pune: '69400.00', Noida: 156000, Chennai: 110500 })
    expect(data.map((d) => d.site)).toEqual(['Noida', 'Chennai', 'Pune'])
  })
})
