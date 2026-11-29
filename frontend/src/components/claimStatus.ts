export type ClaimStatus =
  | 'PENDING_ASSIGNMENT'
  | 'UNDER_REVIEW'
  | 'INFORMATION_REQUESTED'
  | 'APPROVED'
  | 'SETTLED'
  | 'REJECTED'
  | 'WITHDRAWN'

export const ALL_CLAIM_STATUSES: readonly ClaimStatus[] = [
  'PENDING_ASSIGNMENT',
  'UNDER_REVIEW',
  'INFORMATION_REQUESTED',
  'APPROVED',
  'SETTLED',
  'REJECTED',
  'WITHDRAWN',
]

export interface ClaimStatusStyle {
  label: string
  badgeClassName: string
  dotClassName: string
}

export const CLAIM_STATUS_META: Record<ClaimStatus, ClaimStatusStyle> = {
  PENDING_ASSIGNMENT: {
    label: 'Pending Assignment',
    badgeClassName: 'border-amber-200 bg-amber-50 text-amber-800',
    dotClassName: 'bg-amber-500',
  },
  UNDER_REVIEW: {
    label: 'Under Review',
    badgeClassName: 'border-sky-200 bg-sky-50 text-sky-800',
    dotClassName: 'bg-sky-500',
  },
  INFORMATION_REQUESTED: {
    label: 'Info Requested',
    badgeClassName: 'border-orange-200 bg-orange-50 text-orange-800',
    dotClassName: 'bg-orange-500',
  },
  APPROVED: {
    label: 'Approved',
    badgeClassName: 'border-emerald-200 bg-emerald-50 text-emerald-800',
    dotClassName: 'bg-emerald-500',
  },
  SETTLED: {
    label: 'Settled',
    badgeClassName: 'border-teal-200 bg-teal-50 text-teal-800',
    dotClassName: 'bg-teal-600',
  },
  REJECTED: {
    label: 'Rejected',
    badgeClassName: 'border-rose-200 bg-rose-50 text-rose-800',
    dotClassName: 'bg-rose-500',
  },
  WITHDRAWN: {
    label: 'Withdrawn',
    badgeClassName: 'border-slate-200 bg-slate-100 text-slate-700',
    dotClassName: 'bg-slate-400',
  },
}
