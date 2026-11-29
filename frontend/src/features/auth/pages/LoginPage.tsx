import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { AlertCircle, FileCheck2, Loader2 } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import {
  Card,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle,
} from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { parseProblem } from '@/lib/api'
import { useAuth } from '@/features/auth/authContext'
import { AuthLoadingScreen } from '@/features/auth/components/AuthLoadingScreen'
import { loginSchema } from '@/features/auth/schemas'
import type { LoginFormValues } from '@/features/auth/schemas'
import { getHomePathForRole } from '@/features/auth/types'

interface LocationState {
  from?: {
    pathname?: string
    search?: string
  }
}

function getSafeReturnPath(state: unknown, roleHome: string): string {
  if (typeof state !== 'object' || state === null || !('from' in state)) {
    return roleHome
  }
  const from = (state as LocationState).from
  const pathname = from?.pathname
  if (typeof pathname === 'string' && pathname.startsWith(roleHome)) {
    const search = typeof from?.search === 'string' ? from.search : ''
    return `${pathname}${search}`
  }
  return roleHome
}

export function LoginPage() {
  const { user, isAuthenticated, isInitializing, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [serverError, setServerError] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: {
      email: '',
      password: '',
    },
  })

  if (isInitializing) {
    return <AuthLoadingScreen />
  }

  if (isAuthenticated && user) {
    return <Navigate to={getHomePathForRole(user.role)} replace />
  }

  const onSubmit = async (values: LoginFormValues) => {
    setServerError(null)
    try {
      const signedInUser = await login({
        email: values.email.trim(),
        password: values.password,
      })
      toast.success(`Signed in as ${signedInUser.name}.`)
      const roleHome = getHomePathForRole(signedInUser.role)
      const target = getSafeReturnPath(location.state, roleHome)
      navigate(target, { replace: true })
    } catch (error: unknown) {
      const problem = parseProblem(error)
      setServerError(problem.detail)
      if (problem.errors) {
        for (const fieldErr of problem.errors) {
          if (fieldErr.field === 'email' || fieldErr.field === 'password') {
            setError(fieldErr.field, {
              type: 'server',
              message: fieldErr.message,
            })
          }
        }
      }
    }
  }

  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-muted/30 px-4 py-10">
      <div className="w-full max-w-md space-y-6">
        <div className="flex flex-col items-center gap-2 text-center">
          <div className="flex size-10 items-center justify-center rounded-lg border bg-background shadow-xs">
            <FileCheck2 className="size-5 text-foreground" />
          </div>
          <h1 className="text-xl font-semibold tracking-tight text-foreground">
            Claims Platform
          </h1>
          <p className="text-sm text-muted-foreground">
            Sign in to submit, assess, or oversee insurance claims.
          </p>
        </div>

        <Card>
          <CardHeader>
            <CardTitle>Sign in</CardTitle>
            <CardDescription>
              Claimants can register an account; claims officers and managers
              sign in with assigned credentials.
            </CardDescription>
          </CardHeader>

          <form onSubmit={handleSubmit(onSubmit)} noValidate>
            <CardContent className="space-y-4">
              {serverError ? (
                <div
                  role="alert"
                  className="flex items-start gap-2 rounded-lg border border-destructive/30 bg-destructive/5 p-3 text-sm text-destructive"
                >
                  <AlertCircle className="mt-0.5 size-4 shrink-0" />
                  <span>{serverError}</span>
                </div>
              ) : null}

              <div className="space-y-1.5">
                <Label htmlFor="login-email">Email address</Label>
                <Input
                  id="login-email"
                  type="email"
                  autoComplete="email"
                  placeholder="you@example.com"
                  aria-invalid={Boolean(errors.email)}
                  disabled={isSubmitting}
                  {...register('email')}
                />
                {errors.email ? (
                  <p className="text-xs text-destructive">
                    {errors.email.message}
                  </p>
                ) : null}
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="login-password">Password</Label>
                <Input
                  id="login-password"
                  type="password"
                  autoComplete="current-password"
                  placeholder="Enter your password"
                  aria-invalid={Boolean(errors.password)}
                  disabled={isSubmitting}
                  {...register('password')}
                />
                {errors.password ? (
                  <p className="text-xs text-destructive">
                    {errors.password.message}
                  </p>
                ) : null}
              </div>
            </CardContent>

            <CardFooter className="mt-4 flex flex-col gap-3">
              <Button
                type="submit"
                className="w-full"
                size="lg"
                disabled={isSubmitting}
              >
                {isSubmitting ? (
                  <>
                    <Loader2 className="size-4 animate-spin" />
                    Signing in...
                  </>
                ) : (
                  'Sign in'
                )}
              </Button>

              <p className="text-center text-sm text-muted-foreground">
                New claimant?{' '}
                <Link
                  to="/register"
                  className="font-medium text-foreground underline underline-offset-4 hover:text-foreground/80"
                >
                  Create an account
                </Link>
              </p>
            </CardFooter>
          </form>
        </Card>
      </div>
    </div>
  )
}
