import { z } from 'zod'

export function getTodayUtcDateString(): string {
  return new Date().toISOString().slice(0, 10)
}

const DECIMAL_TWO_PLACES = /^\d{1,12}(\.\d{1,2})?$/

export const createClaimSchema = z.object({
  claimType: z.enum(['MOTOR', 'PROPERTY'], {
    message: 'Claim type is required',
  }),
  market: z.string().trim().min(1, 'Market is required'),
  incidentDate: z
    .string()
    .trim()
    .min(1, 'Incident date is required')
    .regex(/^\d{4}-\d{2}-\d{2}$/, 'Enter a valid date (YYYY-MM-DD)')
    .refine((value) => value <= getTodayUtcDateString(), {
      message: 'Incident date must not be in the future',
    }),
  estimatedLoss: z
    .string()
    .trim()
    .min(1, 'Estimated loss is required')
    .regex(
      DECIMAL_TWO_PLACES,
      'Enter a positive amount with at most 2 decimal places',
    )
    .refine(
      (value) => {
        const numeric = Number(value)
        return Number.isFinite(numeric) && numeric >= 0.01 && numeric <= 9999999999.99
      },
      {
        message: 'Estimated loss must be between 0.01 and 9,999,999,999.99',
      },
    ),
  incidentDescription: z
    .string()
    .trim()
    .min(10, 'Incident description must be at least 10 characters')
    .max(4000, 'Incident description must be at most 4000 characters'),
})

export type CreateClaimFormValues = z.infer<typeof createClaimSchema>

export const withdrawClaimSchema = z.object({
  reason: z
    .string()
    .trim()
    .min(5, 'Withdrawal reason must be at least 5 characters')
    .max(1000, 'Withdrawal reason must be at most 1000 characters'),
})

export type WithdrawClaimFormValues = z.infer<typeof withdrawClaimSchema>

export const respondInfoSchema = z.object({
  message: z
    .string()
    .trim()
    .min(1, 'Response message is required')
    .max(4000, 'Response message must be at most 4000 characters'),
})

export type RespondInfoFormValues = z.infer<typeof respondInfoSchema>
