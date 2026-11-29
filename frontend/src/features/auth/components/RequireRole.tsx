import type { ReactNode } from 'react'
import { Navigate, Outlet, useLocation } from 'react-router'
import { useAuth } from '@/features/auth/authContext'
import { AuthLoadingScreen } from '@/features/auth/components/AuthLoadingScreen'
import { getHomePathForRole } from '@/features/auth/types'
import type { UserRole } from '@/features/auth/types'

interface RequireRoleProps {
  allowedRoles: readonly UserRole[]
  children?: ReactNode
}

export function RequireRole({ allowedRoles, children }: RequireRoleProps) {
  const { user, isAuthenticated, isInitializing } = useAuth()
  const location = useLocation()

  if (isInitializing) {
    return <AuthLoadingScreen />
  }

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" state={{ from: location }} replace />
  }

  if (!allowedRoles.includes(user.role)) {
    return <Navigate to={getHomePathForRole(user.role)} replace />
  }

  return children ? <>{children}</> : <Outlet />
}
