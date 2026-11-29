export function formatMoney(
  amount: string | null | undefined,
  currency: string,
): string {
  if (amount == null || amount === '') {
    return '—'
  }
  const numeric = Number(amount)
  if (!Number.isFinite(numeric)) {
    return `${currency} ${amount}`
  }
  try {
    return new Intl.NumberFormat('en-US', {
      style: 'currency',
      currency,
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    }).format(numeric)
  } catch {
    return `${currency} ${amount}`
  }
}

export function formatDate(value: string | null | undefined): string {
  if (!value) {
    return '—'
  }
  const isDateOnly = /^\d{4}-\d{2}-\d{2}$/.test(value)
  const date = new Date(isDateOnly ? `${value}T00:00:00Z` : value)
  if (Number.isNaN(date.getTime())) {
    return value
  }
  return new Intl.DateTimeFormat('en-US', {
    year: 'numeric',
    month: 'short',
    day: '2-digit',
    ...(isDateOnly ? { timeZone: 'UTC' } : {}),
  }).format(date)
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value) {
    return '—'
  }
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) {
    return value
  }
  return new Intl.DateTimeFormat('en-US', {
    year: 'numeric',
    month: 'short',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date)
}
