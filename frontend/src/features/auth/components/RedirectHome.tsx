import { Navigate } from 'react-router'
import { useAuth } from '@/features/auth/authContext'
import { AuthLoadingScreen } from '@/features/auth/components/AuthLoadingScreen'
import { getHomePathForRole } from '@/features/auth/types'

export function RedirectHome() {
  const { user, isAuthenticated, isInitializing } = useAuth()

  if (isInitializing) {
    return <AuthLoadingScreen />
  }

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" replace />
  }

  return <Navigate to={getHomePathForRole(user.role)} replace />
}
