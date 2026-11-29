import { createBrowserRouter, Navigate } from 'react-router'
import { RedirectHome } from '@/features/auth/components/RedirectHome'
import { RequireRole } from '@/features/auth/components/RequireRole'
import { RoleHomePlaceholder } from '@/features/auth/components/RoleHomePlaceholder'
import { LoginPage } from '@/features/auth/pages/LoginPage'
import { RegisterPage } from '@/features/auth/pages/RegisterPage'

export const router = createBrowserRouter([
  {
    path: '/',
    element: <RedirectHome />,
  },
  {
    path: '/login',
    element: <LoginPage />,
  },
  {
    path: '/register',
    element: <RegisterPage />,
  },
  {
    path: '/claimant/*',
    element: (
      <RequireRole allowedRoles={['CLAIMANT']}>
        <RoleHomePlaceholder title="Claimant Portal" />
      </RequireRole>
    ),
  },
  {
    path: '/officer/*',
    element: (
      <RequireRole allowedRoles={['OFFICER']}>
        <RoleHomePlaceholder title="Officer Workspace" />
      </RequireRole>
    ),
  },
  {
    path: '/manager/*',
    element: (
      <RequireRole allowedRoles={['MANAGER']}>
        <RoleHomePlaceholder title="Management Console" />
      </RequireRole>
    ),
  },
  {
    path: '*',
    element: <Navigate to="/" replace />,
  },
])
