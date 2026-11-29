import { z } from 'zod'

const utf8Encoder = new TextEncoder()

function utf8ByteLength(value: string): number {
  return utf8Encoder.encode(value).length
}

export const loginSchema = z.object({
  email: z
    .string()
    .trim()
    .min(1, 'Email is required')
    .email('Email must be a valid email address'),
  password: z.string().min(1, 'Password is required'),
})

export type LoginFormValues = z.infer<typeof loginSchema>

export const registerSchema = z
  .object({
    name: z
      .string()
      .trim()
      .min(1, 'Name is required')
      .max(100, 'Name must be between 1 and 100 characters'),
    email: z
      .string()
      .trim()
      .min(1, 'Email is required')
      .email('Email must be a valid email address')
      .max(254, 'Email must be at most 254 characters'),
    password: z
      .string()
      .min(8, 'Password must be at least 8 characters')
      .refine((value) => utf8ByteLength(value) <= 72, {
        message: 'Password must be at most 72 bytes',
      }),
    confirmPassword: z.string().min(1, 'Please confirm your password'),
  })
  .refine((data) => data.password === data.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Passwords do not match',
  })

export type RegisterFormValues = z.infer<typeof registerSchema>
