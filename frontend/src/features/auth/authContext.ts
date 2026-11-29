import { createContext, useContext } from 'react'
import type {
  LoginRequest,
  LoginResponse,
  User,
} from '@/features/auth/types'

export interface AuthContextValue {
  user: User | null
  token: string | null
  isAuthenticated: boolean
  isInitializing: boolean
  login: (payload: LoginRequest) => Promise<User>
  logout: () => void
  setSession: (response: LoginResponse) => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider')
  }
  return context
}
