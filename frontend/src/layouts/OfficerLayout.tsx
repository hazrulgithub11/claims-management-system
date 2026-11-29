import { Briefcase, Inbox, LayoutDashboard, Users } from 'lucide-react'
import { AppShell } from '@/layouts/AppShell'
import type { NavItem } from '@/layouts/navTypes'

const OFFICER_NAV_ITEMS: readonly NavItem[] = [
  {
    label: 'Overview',
    to: '/officer',
    icon: LayoutDashboard,
    end: true,
  },
  {
    label: 'Shared Queue',
    to: '/officer/queue',
    icon: Inbox,
  },
  {
    label: 'My Claims',
    to: '/officer/claims',
    icon: Briefcase,
  },
  {
    label: 'Team',
    to: '/officer/team',
    icon: Users,
  },
]

export function OfficerLayout() {
  return (
    <AppShell workspaceLabel="Officer Workspace" navItems={OFFICER_NAV_ITEMS} />
  )
}
