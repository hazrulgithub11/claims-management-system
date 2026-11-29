import type { StoredSession, User, UserRole } from '@/features/auth/types'

const AUTH_STORAGE_KEY = 'claims_platform_auth_session'

const VALID_ROLES: ReadonlySet<string> = new Set<UserRole>([
  'CLAIMANT',
  'OFFICER',
  'MANAGER',
])

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}

function isValidRole(value: unknown): value is UserRole {
  return typeof value === 'string' && VALID_ROLES.has(value)
}

function isValidUser(value: unknown): value is User {
  if (!isRecord(value)) {
    return false
  }
  return (
    typeof value.id === 'number' &&
    typeof value.name === 'string' &&
    typeof value.email === 'string' &&
    isValidRole(value.role)
  )
}

export function isSessionExpired(expiresAt: string): boolean {
  const expiresMs = Date.parse(expiresAt)
  if (Number.isNaN(expiresMs)) {
    return true
  }
  return expiresMs <= Date.now()
}

export function saveSession(session: StoredSession): void {
  try {
    sessionStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(session))
  } catch {
    // Ignore storage errors in restricted browsing modes; in-memory auth still works.
  }
}

export function clearSession(): void {
  try {
    sessionStorage.removeItem(AUTH_STORAGE_KEY)
  } catch {
    // Ignore storage errors.
  }
}

export function loadSession(): StoredSession | null {
  try {
    const raw = sessionStorage.getItem(AUTH_STORAGE_KEY)
    if (!raw) {
      return null
    }
    const parsed: unknown = JSON.parse(raw)
    if (
      !isRecord(parsed) ||
      typeof parsed.accessToken !== 'string' ||
      parsed.accessToken.trim() === '' ||
      typeof parsed.expiresAt !== 'string' ||
      !isValidUser(parsed.user)
    ) {
      clearSession()
      return null
    }
    if (isSessionExpired(parsed.expiresAt)) {
      clearSession()
      return null
    }
    return {
      accessToken: parsed.accessToken,
      expiresAt: parsed.expiresAt,
      user: parsed.user,
    }
  } catch {
    clearSession()
    return null
  }
}
