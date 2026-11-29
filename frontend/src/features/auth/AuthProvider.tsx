import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { toast } from 'sonner'
import { configureApiAuth } from '@/lib/api'
import { queryClient } from '@/lib/queryClient'
import { fetchMe, loginRequest } from '@/features/auth/api'
import { AuthContext } from '@/features/auth/authContext'
import type { AuthContextValue } from '@/features/auth/authContext'
import {
  clearSession,
  loadSession,
  saveSession,
} from '@/features/auth/authStorage'
import type {
  LoginRequest,
  LoginResponse,
  StoredSession,
  User,
} from '@/features/auth/types'

interface AuthProviderProps {
  children: ReactNode
}

export function AuthProvider({ children }: AuthProviderProps) {
  const [user, setUser] = useState<User | null>(null)
  const [token, setToken] = useState<string | null>(null)
  const [isInitializing, setIsInitializing] = useState<boolean>(
    () => loadSession() !== null,
  )

  const tokenRef = useRef<string | null>(null)

  const handleUnauthorized = useCallback(() => {
    const hadSession = tokenRef.current !== null
    tokenRef.current = null
    clearSession()
    setToken(null)
    setUser(null)
    queryClient.clear()
    if (hadSession) {
      toast.error('Session expired. Please sign in again.')
    }
  }, [])

  const setSession = useCallback((response: LoginResponse) => {
    const stored: StoredSession = {
      accessToken: response.accessToken,
      expiresAt: response.expiresAt,
      user: response.user,
    }
    tokenRef.current = response.accessToken
    saveSession(stored)
    queryClient.clear()
    setToken(response.accessToken)
    setUser(response.user)
  }, [])

  const login = useCallback(
    async (payload: LoginRequest): Promise<User> => {
      const response = await loginRequest(payload)
      setSession(response)
      return response.user
    },
    [setSession],
  )

  const logout = useCallback(() => {
    tokenRef.current = null
    clearSession()
    setToken(null)
    setUser(null)
    queryClient.clear()
  }, [])

  useEffect(() => {
    configureApiAuth(() => tokenRef.current, handleUnauthorized)
  }, [handleUnauthorized])

  useEffect(() => {
    if (!isInitializing) {
      return
    }
    let cancelled = false
    const stored = loadSession()
    if (!stored) {
      tokenRef.current = null
      queueMicrotask(() => {
        if (!cancelled) {
          setIsInitializing(false)
        }
      })
      return () => {
        cancelled = true
      }
    }

    tokenRef.current = stored.accessToken
    configureApiAuth(() => tokenRef.current, handleUnauthorized)

    fetchMe()
      .then((freshUser) => {
        if (cancelled) {
          return
        }
        const refreshed: StoredSession = {
          accessToken: stored.accessToken,
          expiresAt: stored.expiresAt,
          user: freshUser,
        }
        saveSession(refreshed)
        tokenRef.current = stored.accessToken
        setToken(stored.accessToken)
        setUser(freshUser)
        setIsInitializing(false)
      })
      .catch(() => {
        if (cancelled) {
          return
        }
        tokenRef.current = null
        clearSession()
        setToken(null)
        setUser(null)
        setIsInitializing(false)
      })

    return () => {
      cancelled = true
    }
  }, [handleUnauthorized, isInitializing])

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      token,
      isAuthenticated: Boolean(user && token),
      isInitializing,
      login,
      logout,
      setSession,
    }),
    [user, token, isInitializing, login, logout, setSession],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
