import {
  BarChart3,
  FileText,
  Landmark,
  LayoutDashboard,
  Users,
} from 'lucide-react'
import { AppShell } from '@/layouts/AppShell'
import type { NavItem } from '@/layouts/navTypes'

const MANAGER_NAV_ITEMS: readonly NavItem[] = [
  {
    label: 'Dashboard',
    to: '/manager',
    icon: LayoutDashboard,
    end: true,
  },
  {
    label: 'All Claims',
    to: '/manager/claims',
    icon: FileText,
  },
  {
    label: 'Workload',
    to: '/manager/workload',
    icon: Users,
  },
  {
    label: 'Performance',
    to: '/manager/performance',
    icon: BarChart3,
  },
  {
    label: 'Liability Exposure',
    to: '/manager/liability',
    icon: Landmark,
  },
]

export function ManagerLayout() {
  return (
    <AppShell
      workspaceLabel="Management Console"
      navItems={MANAGER_NAV_ITEMS}
    />
  )
}
