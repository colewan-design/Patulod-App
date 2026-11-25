// Timestamps arrive in UTC and are shown in Philippine time (stack.md §5).
const zone = 'Asia/Manila'

export function dateTime(iso) {
  if (!iso) return '—'
  return new Date(iso).toLocaleString('en-PH', { timeZone: zone, dateStyle: 'medium', timeStyle: 'short' })
}

/** "2027-03-14" as "14 Mar 2027". Dates without a time are not shifted by time zone. */
export function date(ymd) {
  if (!ymd) return '—'
  const [y, m, d] = ymd.split('-').map(Number)
  return new Date(Date.UTC(y, m - 1, d)).toLocaleDateString('en-PH', { timeZone: 'UTC', dateStyle: 'medium' })
}

/** Days from today until a "YYYY-MM-DD" date; negative once it has passed. */
export function daysUntil(ymd) {
  const [y, m, d] = ymd.split('-').map(Number)
  const today = new Date()
  const start = Date.UTC(today.getFullYear(), today.getMonth(), today.getDate())
  return Math.round((Date.UTC(y, m - 1, d) - start) / 86_400_000)
}

export function relative(iso) {
  if (!iso) return ''
  const minutes = Math.round((Date.now() - new Date(iso).getTime()) / 60_000)
  if (minutes < 1) return 'just now'
  if (minutes < 60) return `${minutes} min ago`
  const hours = Math.round(minutes / 60)
  if (hours < 24) return `${hours} h ago`
  const days = Math.round(hours / 24)
  return days === 1 ? 'yesterday' : `${days} days ago`
}

/** "+639171234567" as "0917 123 4567", the way people here write it. */
export function mobile(e164) {
  if (!e164 || !/^\+639\d{9}$/.test(e164)) return e164 ?? '—'
  const local = `0${e164.slice(3)}`
  return `${local.slice(0, 4)} ${local.slice(4, 7)} ${local.slice(7)}`
}

export const riderStatus = {
  pending: { label: 'Waiting for review', color: 'lime', text: 'black' },
  approved: { label: 'Approved', color: 'black', text: 'lime' },
  rejected: { label: 'Rejected', color: 'error', text: 'white' },
  suspended: { label: 'Suspended', color: 'error', text: 'white' },
}
