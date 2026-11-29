import { useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'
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
import { registerRequest } from '@/features/auth/api'
import { useAuth } from '@/features/auth/authContext'
import { AuthLoadingScreen } from '@/features/auth/components/AuthLoadingScreen'
import { registerSchema } from '@/features/auth/schemas'
import type { RegisterFormValues } from '@/features/auth/schemas'
import { getHomePathForRole } from '@/features/auth/types'

export function RegisterPage() {
  const { user, isAuthenticated, isInitializing, login } = useAuth()
  const navigate = useNavigate()
  const [serverError, setServerError] = useState<string | null>(null)

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<RegisterFormValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: {
      name: '',
      email: '',
      password: '',
      confirmPassword: '',
    },
  })

  if (isInitializing) {
    return <AuthLoadingScreen />
  }

  if (isAuthenticated && user) {
    return <Navigate to={getHomePathForRole(user.role)} replace />
  }

  const onSubmit = async (values: RegisterFormValues) => {
    setServerError(null)
    const trimmedName = values.name.trim()
    const trimmedEmail = values.email.trim()

    try {
      await registerRequest({
        name: trimmedName,
        email: trimmedEmail,
        password: values.password,
      })
    } catch (error: unknown) {
      const problem = parseProblem(error)
      setServerError(problem.detail)
      if (problem.errors) {
        for (const fieldErr of problem.errors) {
          if (
            fieldErr.field === 'name' ||
            fieldErr.field === 'email' ||
            fieldErr.field === 'password'
          ) {
            setError(fieldErr.field, {
              type: 'server',
              message: fieldErr.message,
            })
          }
        }
      }
      return
    }

    try {
      const signedInUser = await login({
        email: trimmedEmail,
        password: values.password,
      })
      toast.success('Account created. Welcome!')
      navigate(getHomePathForRole(signedInUser.role), { replace: true })
    } catch {
      toast.success('Account created. Please sign in.')
      navigate('/login', { replace: true })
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
            Create a claimant account to submit and track your claims.
          </p>
        </div>

        <Card>
          <CardHeader>
            <CardTitle>Create claimant account</CardTitle>
            <CardDescription>
              Self-registration is for claimants. Staff members sign in with
              their assigned credentials.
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
                <Label htmlFor="register-name">Full name</Label>
                <Input
                  id="register-name"
                  type="text"
                  autoComplete="name"
                  placeholder="Aisha Rahman"
                  aria-invalid={Boolean(errors.name)}
                  disabled={isSubmitting}
                  {...register('name')}
                />
                {errors.name ? (
                  <p className="text-xs text-destructive">
                    {errors.name.message}
                  </p>
                ) : null}
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="register-email">Email address</Label>
                <Input
                  id="register-email"
                  type="email"
                  autoComplete="email"
                  placeholder="aisha@example.com"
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
                <Label htmlFor="register-password">Password</Label>
                <Input
                  id="register-password"
                  type="password"
                  autoComplete="new-password"
                  placeholder="At least 8 characters"
                  aria-invalid={Boolean(errors.password)}
                  disabled={isSubmitting}
                  {...register('password')}
                />
                {errors.password ? (
                  <p className="text-xs text-destructive">
                    {errors.password.message}
                  </p>
                ) : (
                  <p className="text-xs text-muted-foreground">
                    Must be between 8 characters and 72 bytes.
                  </p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="register-confirm-password">
                  Confirm password
                </Label>
                <Input
                  id="register-confirm-password"
                  type="password"
                  autoComplete="new-password"
                  placeholder="Re-enter your password"
                  aria-invalid={Boolean(errors.confirmPassword)}
                  disabled={isSubmitting}
                  {...register('confirmPassword')}
                />
                {errors.confirmPassword ? (
                  <p className="text-xs text-destructive">
                    {errors.confirmPassword.message}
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
                    Creating account...
                  </>
                ) : (
                  'Create account'
                )}
              </Button>

              <p className="text-center text-sm text-muted-foreground">
                Already have an account?{' '}
                <Link
                  to="/login"
                  className="font-medium text-foreground underline underline-offset-4 hover:text-foreground/80"
                >
                  Sign in
                </Link>
              </p>
            </CardFooter>
          </form>
        </Card>
      </div>
    </div>
  )
}
