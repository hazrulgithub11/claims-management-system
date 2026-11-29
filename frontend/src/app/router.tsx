import { createBrowserRouter, Navigate } from 'react-router'
import { ComingSoonPage } from '@/components/ComingSoonPage'
import { RedirectHome } from '@/features/auth/components/RedirectHome'
import { RequireRole } from '@/features/auth/components/RequireRole'
import { LoginPage } from '@/features/auth/pages/LoginPage'
import { RegisterPage } from '@/features/auth/pages/RegisterPage'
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
        element: (
          <ComingSoonPage
            title="Claimant Overview"
            description="Summary of your submitted claims and recent activity."
          />
        ),
      },
      {
        path: 'claims',
        element: (
          <ComingSoonPage
            title="My Claims"
            description="Browse and filter all claims you have submitted."
          />
        ),
      },
      {
        path: 'claims/new',
        element: (
          <ComingSoonPage
            title="Submit Claim"
            description="Report a new motor or property incident."
          />
        ),
      },
      {
        path: 'claims/:id',
        element: (
          <ComingSoonPage
            title="Claim Details"
            description="Track timeline updates, documents, and information requests."
          />
        ),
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
        element: (
          <ComingSoonPage
            title="Officer Overview"
            description="Queue status and your assigned workload."
          />
        ),
      },
      {
        path: 'queue',
        element: (
          <ComingSoonPage
            title="Shared Queue"
            description="Pending claims awaiting pickup, ordered oldest first."
          />
        ),
      },
      {
        path: 'claims',
        element: (
          <ComingSoonPage
            title="My Assigned Claims"
            description="Claims currently assigned to you for assessment."
          />
        ),
      },
      {
        path: 'claims/:id',
        element: (
          <ComingSoonPage
            title="Claim Assessment"
            description="Review documents, request information, decide, or settle."
          />
        ),
      },
      {
        path: 'team',
        element: (
          <ComingSoonPage
            title="Team Workload & Performance"
            description="Read-only visibility into team workload and turnaround."
          />
        ),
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
        element: (
          <ComingSoonPage
            title="Management Dashboard"
            description="Operational claim volumes and exposure overview."
          />
        ),
      },
      {
        path: 'claims',
        element: (
          <ComingSoonPage
            title="All Claims"
            description="Search and filter claims across all markets and officers."
          />
        ),
      },
      {
        path: 'claims/:id',
        element: (
          <ComingSoonPage
            title="Claim Review"
            description="Inspect claim history, reassign officers, or record decisions."
          />
        ),
      },
      {
        path: 'workload',
        element: (
          <ComingSoonPage
            title="Officer Workload"
            description="Active claim distribution across claims officers."
          />
        ),
      },
      {
        path: 'performance',
        element: (
          <ComingSoonPage
            title="Team Performance"
            description="Decision volumes, releases, and turnaround metrics."
          />
        ),
      },
      {
        path: 'liability',
        element: (
          <ComingSoonPage
            title="Liability Exposure"
            description="Per-currency open, approved, and settled exposure."
          />
        ),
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
