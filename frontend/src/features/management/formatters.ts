import type { UserRole } from '@/features/auth/types'

export function formatHours(value: number | string | null | undefined): string {
  if (value === null || value === undefined || value === '') {
    return '—'
  }
  const numeric = typeof value === 'number' ? value : Number(value)
  if (!Number.isFinite(numeric)) {
    return '—'
  }
  return `${numeric.toFixed(1)} h`
}

export function formatDurationBetween(
  startIso: string | null | undefined,
  endIso: string | null | undefined,
): string {
  if (!startIso || !endIso) {
    return '—'
  }
  const startMs = Date.parse(startIso)
  const endMs = Date.parse(endIso)
  if (!Number.isFinite(startMs) || !Number.isFinite(endMs)) {
    return '—'
  }
  const diffMinutes = Math.max(0, Math.floor((endMs - startMs) / 60_000))
  if (diffMinutes < 1) {
    return '< 1m'
  }
  const days = Math.floor(diffMinutes / (60 * 24))
  const hours = Math.floor((diffMinutes % (60 * 24)) / 60)
  const minutes = diffMinutes % 60

  if (days > 0) {
    return hours > 0 ? `${days}d ${hours}h` : `${days}d`
  }
  if (hours > 0) {
    return minutes > 0 ? `${hours}h ${minutes}m` : `${hours}h`
  }
  return `${minutes}m`
}

export function formatRoleLabel(role: UserRole): string {
  switch (role) {
    case 'MANAGER':
      return 'Manager'
    case 'OFFICER':
      return 'Officer'
    case 'CLAIMANT':
      return 'Claimant'
  }
}
