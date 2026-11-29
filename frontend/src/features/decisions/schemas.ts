import { z } from 'zod'

const DECIMAL_TWO_PLACES = /^\d{1,12}(\.\d{1,2})?$/

export const approveClaimSchema = z.object({
  settlementAmount: z
    .string()
    .trim()
    .min(1, 'Settlement amount is required')
    .regex(
      DECIMAL_TWO_PLACES,
      'Enter a positive amount with at most 2 decimal places',
    )
    .refine(
      (value) => {
        const numeric = Number(value)
        return (
          Number.isFinite(numeric) &&
          numeric >= 0.01 &&
          numeric <= 999_999_999_999.99
        )
      },
      {
        message: 'Settlement amount must be greater than 0',
      },
    ),
  note: z
    .string()
    .trim()
    .max(1000, 'Approval note must not exceed 1000 characters'),
})

export type ApproveClaimFormValues = z.infer<typeof approveClaimSchema>
