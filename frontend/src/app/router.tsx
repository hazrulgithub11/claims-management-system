import { createBrowserRouter, Navigate } from 'react-router'
import { OfficerMyClaimsPage } from '@/features/assignments/pages/OfficerMyClaimsPage'
import { OfficerOverviewPage } from '@/features/assignments/pages/OfficerOverviewPage'
import { OfficerQueuePage } from '@/features/assignments/pages/OfficerQueuePage'
import { RedirectHome } from '@/features/auth/components/RedirectHome'
import { RequireRole } from '@/features/auth/components/RequireRole'
import { LoginPage } from '@/features/auth/pages/LoginPage'
import { RegisterPage } from '@/features/auth/pages/RegisterPage'
import { ClaimantClaimDetailPage } from '@/features/claims/pages/ClaimantClaimDetailPage'
import { ClaimantClaimsPage } from '@/features/claims/pages/ClaimantClaimsPage'
import { ClaimantOverviewPage } from '@/features/claims/pages/ClaimantOverviewPage'
import { ManagerClaimDetailPage } from '@/features/claims/pages/ManagerClaimDetailPage'
import { ManagerClaimsPage } from '@/features/claims/pages/ManagerClaimsPage'
import { OfficerAssessmentPage } from '@/features/claims/pages/OfficerAssessmentPage'
import { SubmitClaimPage } from '@/features/claims/pages/SubmitClaimPage'
import { ManagerDashboardPage } from '@/features/management/pages/ManagerDashboardPage'
import { ManagerLiabilityPage } from '@/features/management/pages/ManagerLiabilityPage'
import { ManagerPerformancePage } from '@/features/management/pages/ManagerPerformancePage'
import { ManagerWorkloadPage } from '@/features/management/pages/ManagerWorkloadPage'
import { OfficerTeamPage } from '@/features/management/pages/OfficerTeamPage'
import { ClaimantLayout } from '@/layouts/ClaimantLayout'
import { ManagerLayout } from '@/layouts/ManagerLayout'
import { OfficerLayout } from '@/layouts/OfficerLayout'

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
    path: '/claimant',
    element: (
      <RequireRole allowedRoles={['CLAIMANT']}>
        <ClaimantLayout />
      </RequireRole>
    ),
    children: [
      {
        index: true,
        element: <ClaimantOverviewPage />,
      },
      {
        path: 'claims',
        element: <ClaimantClaimsPage />,
      },
      {
        path: 'claims/new',
        element: <SubmitClaimPage />,
      },
      {
        path: 'claims/:id',
        element: <ClaimantClaimDetailPage />,
      },
      {
        path: '*',
        element: <Navigate to="/claimant" replace />,
      },
    ],
  },
  {
    path: '/officer',
    element: (
      <RequireRole allowedRoles={['OFFICER']}>
        <OfficerLayout />
      </RequireRole>
    ),
    children: [
      {
        index: true,
        element: <OfficerOverviewPage />,
      },
      {
        path: 'queue',
        element: <OfficerQueuePage />,
      },
      {
        path: 'claims',
        element: <OfficerMyClaimsPage />,
      },
      {
        path: 'claims/:id',
        element: <OfficerAssessmentPage />,
      },
      {
        path: 'team',
        element: <OfficerTeamPage />,
      },
      {
        path: '*',
        element: <Navigate to="/officer" replace />,
      },
    ],
  },
  {
    path: '/manager',
    element: (
      <RequireRole allowedRoles={['MANAGER']}>
        <ManagerLayout />
      </RequireRole>
    ),
    children: [
      {
        index: true,
        element: <ManagerDashboardPage />,
      },
      {
        path: 'claims',
        element: <ManagerClaimsPage />,
      },
      {
        path: 'claims/:id',
        element: <ManagerClaimDetailPage />,
      },
      {
        path: 'workload',
        element: <ManagerWorkloadPage />,
      },
      {
        path: 'performance',
        element: <ManagerPerformancePage />,
      },
      {
        path: 'liability',
        element: <ManagerLiabilityPage />,
      },
      {
        path: '*',
        element: <Navigate to="/manager" replace />,
      },
    ],
  },
  {
    path: '*',
    element: <Navigate to="/" replace />,
  },
])
