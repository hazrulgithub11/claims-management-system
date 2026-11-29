import { formatMoney } from '@/lib/format'
import { cn } from '@/lib/utils'

interface MoneyProps {
  amount: string | null | undefined
  currency: string
  className?: string
}

export function Money({ amount, currency, className }: MoneyProps) {
  return (
    <span className={cn('tabular-nums', className)}>
      {formatMoney(amount, currency)}
    </span>
  )
}
