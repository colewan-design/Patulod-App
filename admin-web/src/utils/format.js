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

/** Integer centavos as pesos: 9000 → "₱90", 28980 → "₱289.80". */
export function peso(centavos) {
  if (centavos === null || centavos === undefined) return '—'
  const whole = centavos % 100 === 0
  return `₱${(centavos / 100).toLocaleString('en-PH', { minimumFractionDigits: whole ? 0 : 2, maximumFractionDigits: 2 })}`
}

export const errandStatus = {
  open: { label: 'Open for offers', color: 'lime', text: 'black' },
  assigned: { label: 'Rider chosen', color: 'black', text: 'lime' },
  on_the_way: { label: 'On the way', color: 'black', text: 'lime' },
  picked_up_or_purchased: { label: 'Picked up', color: 'black', text: 'lime' },
  delivering_or_in_progress: { label: 'Last leg', color: 'black', text: 'lime' },
  completed: { label: 'Done', color: 'grey-lighten-2', text: 'black' },
  cancelled: { label: 'Cancelled', color: 'error', text: 'white' },
  expired: { label: 'Expired', color: 'grey-lighten-2', text: 'black' },
  reported: { label: 'Under review', color: 'error', text: 'white' },
}

export const errandCategory = {
  parcel: 'Parcel',
  pabili: 'Pabili',
  food_pickup: 'Food pickup',
  queueing: 'Queueing',
  custom: 'Custom',
  ride: 'Ride',
}

export const paymentMethod = { cash: 'Cash', gcash: 'GCash' }

/** Why someone reported the other side, in words that fit either side's report. */
export const reportReason = {
  unsafe: 'Unsafe or threatening',
  harassment: 'Harassment or rudeness',
  no_show: "Didn't show up or went silent",
  payment: 'Payment problem',
  items: 'Items missing, wrong or damaged',
  prohibited: "Errand isn't allowed",
  fake: 'Fake errand or account',
  other: 'Something else',
}

/** Every account is a customer, so the label names the most that they are. */
export function roleLabel(roles) {
  if (roles.includes('admin')) return 'Administrator'
  return roles.includes('rider') ? 'Rider' : 'Customer'
}

/** Who did something to an errand, as its timeline says it. */
export const errandActor = {
  customer: 'Customer',
  rider: 'Rider',
  admin: 'Komyuter',
  patulod: 'Komyuter',
  system: 'Komyuter (automatic)',
}
