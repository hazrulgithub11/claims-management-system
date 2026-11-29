import { FilePlus2, FileText, LayoutDashboard } from 'lucide-react'
import { AppShell } from '@/layouts/AppShell'
import type { NavItem } from '@/layouts/navTypes'

const CLAIMANT_NAV_ITEMS: readonly NavItem[] = [
  {
    label: 'Overview',
    to: '/claimant',
    icon: LayoutDashboard,
    end: true,
  },
  {
    label: 'My Claims',
    to: '/claimant/claims',
    icon: FileText,
    match: (pathname) =>
      pathname === '/claimant/claims' ||
      (pathname.startsWith('/claimant/claims/') &&
        pathname !== '/claimant/claims/new'),
  },
  {
    label: 'Submit Claim',
    to: '/claimant/claims/new',
    icon: FilePlus2,
    end: true,
  },
]

export function ClaimantLayout() {
  return (
    <AppShell workspaceLabel="Claimant Portal" navItems={CLAIMANT_NAV_ITEMS} />
  )
}
