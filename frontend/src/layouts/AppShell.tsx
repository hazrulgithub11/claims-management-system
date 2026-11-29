import { useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router'
import {
  ChevronDown,
  FileCheck2,
  LogOut,
  Menu,
  User as UserIcon,
  X,
} from 'lucide-react'
import { toast } from 'sonner'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuGroup,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { useAuth } from '@/features/auth/authContext'
import { formatRoleLabel, getHomePathForRole } from '@/features/auth/types'
import type { NavItem } from '@/layouts/navTypes'
import { cn } from '@/lib/utils'

interface AppShellProps {
  workspaceLabel: string
  navItems: readonly NavItem[]
}

export function AppShell({ workspaceLabel, navItems }: AppShellProps) {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false)

  const homePath = user ? getHomePathForRole(user.role) : '/'
  const roleLabel = user ? formatRoleLabel(user.role) : ''

  const handleSignOut = () => {
    logout()
    toast.success('Signed out.')
    navigate('/login', { replace: true })
  }

  const renderNavLink = (item: NavItem, onSelect?: () => void) => {
    const Icon = item.icon
    return (
      <NavLink
        key={item.to}
        to={item.to}
        end={item.end}
        onClick={onSelect}
        className={({ isActive }) => {
          const active = item.match ? item.match(location.pathname) : isActive
          return cn(
            'flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm transition-colors',
            active
              ? 'bg-secondary font-medium text-foreground shadow-2xs'
              : 'text-muted-foreground hover:bg-muted/70 hover:text-foreground',
          )
        }}
      >
        <Icon className="size-4 shrink-0" />
        <span className="truncate">{item.label}</span>
      </NavLink>
    )
  }

  return (
    <div className="flex min-h-screen bg-muted/25 text-foreground">
      {/* Desktop sidebar */}
      <aside className="hidden w-60 shrink-0 flex-col border-r bg-background md:flex">
        <div className="flex h-14 items-center gap-2.5 border-b px-4">
          <Link
            to={homePath}
            className="flex min-w-0 items-center gap-2.5 focus-visible:outline-none"
          >
            <div className="flex size-8 shrink-0 items-center justify-center rounded-lg border bg-muted/40">
              <FileCheck2 className="size-4 text-foreground" />
            </div>
            <div className="min-w-0">
              <p className="truncate text-sm font-semibold leading-tight text-foreground">
                Claims Platform
              </p>
              <p className="truncate text-[11px] text-muted-foreground">
                {workspaceLabel}
              </p>
            </div>
          </Link>
        </div>

        <nav
          aria-label="Workspace navigation"
          className="flex-1 space-y-1 p-3"
        >
          {navItems.map((item) => renderNavLink(item))}
        </nav>

        <div className="border-t p-3">
          <div className="rounded-lg bg-muted/40 px-3 py-2">
            <p className="truncate text-xs font-medium text-foreground">
              {user?.name}
            </p>
            <p className="truncate text-[11px] text-muted-foreground">
              {user?.email}
            </p>
          </div>
        </div>
      </aside>

      {/* Main column */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 flex h-14 items-center justify-between gap-3 border-b bg-background/95 px-4 backdrop-blur-xs sm:px-6">
          <div className="flex items-center gap-2.5">
            <Button
              variant="ghost"
              size="icon-sm"
              className="md:hidden"
              aria-label={mobileMenuOpen ? 'Close navigation' : 'Open navigation'}
              aria-expanded={mobileMenuOpen}
              onClick={() => setMobileMenuOpen((prev) => !prev)}
            >
              {mobileMenuOpen ? (
                <X className="size-4" />
              ) : (
                <Menu className="size-4" />
              )}
            </Button>

            <Link
              to={homePath}
              className="flex items-center gap-2 md:hidden"
            >
              <FileCheck2 className="size-4 text-foreground" />
              <span className="text-sm font-semibold">Claims Platform</span>
            </Link>

            <span className="hidden text-sm font-medium text-muted-foreground md:inline">
              {workspaceLabel}
            </span>
          </div>

          <div className="flex items-center gap-2.5">
            {roleLabel ? (
              <Badge
                variant="secondary"
                className="hidden rounded-full px-2.5 text-xs font-medium sm:inline-flex"
              >
                {roleLabel}
              </Badge>
            ) : null}

            <DropdownMenu>
              <DropdownMenuTrigger
                render={
                  <Button
                    variant="ghost"
                    size="sm"
                    className="gap-1.5 px-2 font-normal"
                  />
                }
              >
                <span className="flex size-6 items-center justify-center rounded-full border bg-muted text-muted-foreground">
                  <UserIcon className="size-3.5" />
                </span>
                <span className="max-w-36 truncate text-sm font-medium text-foreground">
                  {user?.name ?? 'Account'}
                </span>
                <ChevronDown className="size-3.5 text-muted-foreground" />
              </DropdownMenuTrigger>

              <DropdownMenuContent align="end" className="w-56">
                <DropdownMenuGroup>
                  <DropdownMenuLabel className="font-normal">
                    <div className="flex flex-col gap-0.5 py-0.5">
                      <span className="truncate text-sm font-medium text-foreground">
                        {user?.name}
                      </span>
                      <span className="truncate text-xs text-muted-foreground">
                        {user?.email}
                      </span>
                      {roleLabel ? (
                        <span className="text-[11px] font-medium text-muted-foreground">
                          {roleLabel}
                        </span>
                      ) : null}
                    </div>
                  </DropdownMenuLabel>
                </DropdownMenuGroup>

                <DropdownMenuSeparator />

                <DropdownMenuItem
                  variant="destructive"
                  onClick={handleSignOut}
                >
                  <LogOut className="size-4" />
                  Sign out
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
          </div>
        </header>

        {/* Mobile navigation drawer */}
        {mobileMenuOpen ? (
          <nav
            aria-label="Mobile navigation"
            className="border-b bg-background px-4 py-3 md:hidden"
          >
            <div className="flex flex-col gap-1">
              {navItems.map((item) =>
                renderNavLink(item, () => setMobileMenuOpen(false)),
              )}
            </div>
          </nav>
        ) : null}

        <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6 lg:px-8">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
