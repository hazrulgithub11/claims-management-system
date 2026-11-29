export type UserRole = 'CLAIMANT' | 'OFFICER' | 'MANAGER'

export interface User {
  id: number
  name: string
  email: string
  role: UserRole
}

export interface LoginRequest {
  email: string
  password: string
}

export interface LoginResponse {
  accessToken: string
  tokenType: string
  expiresAt: string
  user: User
}

export interface RegisterRequest {
  name: string
  email: string
  password: string
}

export interface StoredSession {
  accessToken: string
  expiresAt: string
  user: User
}

export function getHomePathForRole(role: UserRole): string {
  switch (role) {
    case 'CLAIMANT':
      return '/claimant'
    case 'OFFICER':
      return '/officer'
    case 'MANAGER':
      return '/manager'
  }
}

export function formatRoleLabel(role: UserRole): string {
  switch (role) {
    case 'CLAIMANT':
      return 'Claimant'
    case 'OFFICER':
      return 'Claims Officer'
    case 'MANAGER':
      return 'Claims Manager'
  }
}
