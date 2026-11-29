import axios from 'axios'

export interface FieldValidationError {
  field: string
  message: string
}

export interface ProblemDetail {
  type?: string
  title: string
  status: number
  detail: string
  instance?: string
  code: string
  errors?: FieldValidationError[]
}

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface PersonSummary {
  id: number | null
  name: string
}

let accessTokenGetter: () => string | null = () => null
let unauthorizedHandler: (() => void) | null = null

export function configureApiAuth(
  getToken: () => string | null,
  onUnauthorized: () => void,
): void {
  accessTokenGetter = getToken
  unauthorizedHandler = onUnauthorized
}

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  headers: {
    Accept: 'application/json',
  },
})

api.interceptors.request.use((config) => {
  const token = accessTokenGetter()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

api.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      const url = error.config?.url ?? ''
      const isPublicAuth =
        url.includes('/auth/login') || url.includes('/auth/register')
      if (!isPublicAuth && unauthorizedHandler) {
        unauthorizedHandler()
      }
    }
    return Promise.reject(error)
  },
)

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}

function parseFieldErrors(value: unknown): FieldValidationError[] | undefined {
  if (!Array.isArray(value)) {
    return undefined
  }
  const parsed: FieldValidationError[] = []
  for (const item of value) {
    if (
      isRecord(item) &&
      typeof item.field === 'string' &&
      typeof item.message === 'string'
    ) {
      parsed.push({ field: item.field, message: item.message })
    }
  }
  return parsed.length > 0 ? parsed : undefined
}

export const CONFLICT_ERROR_CODES = new Set<string>([
  'CLAIM_ALREADY_ASSIGNED',
  'INVALID_STATE_TRANSITION',
  'CONCURRENT_MODIFICATION',
  'DOCUMENTS_LOCKED',
  'DOCUMENT_LIMIT_REACHED',
])

export function isConflictError(error: unknown): boolean {
  const problem = parseProblem(error)
  return problem.status === 409 || CONFLICT_ERROR_CODES.has(problem.code)
}

export function isForbiddenOrNotFoundError(error: unknown): boolean {
  const problem = parseProblem(error)
  return (
    problem.status === 403 ||
    problem.status === 404 ||
    problem.code === 'FORBIDDEN' ||
    problem.code === 'CLAIM_NOT_ASSIGNED_TO_YOU' ||
    problem.code === 'CLAIM_NOT_FOUND' ||
    problem.code === 'DOCUMENT_NOT_FOUND'
  )
}

export function parseProblem(error: unknown): ProblemDetail {
  if (axios.isAxiosError(error)) {
    const status = error.response?.status ?? 0
    const data: unknown = error.response?.data

    if (isRecord(data)) {
      return {
        type: typeof data.type === 'string' ? data.type : undefined,
        title:
          typeof data.title === 'string'
            ? data.title
            : status > 0
              ? `Request failed (${status})`
              : 'Network error',
        status: typeof data.status === 'number' ? data.status : status,
        detail:
          typeof data.detail === 'string'
            ? data.detail
            : error.message || 'An unexpected error occurred.',
        instance: typeof data.instance === 'string' ? data.instance : undefined,
        code: typeof data.code === 'string' ? data.code : 'UNKNOWN_ERROR',
        errors: parseFieldErrors(data.errors),
      }
    }

    if (status === 0) {
      return {
        title: 'Network error',
        status: 0,
        detail: 'Unable to reach the server. Please check your connection.',
        code: 'NETWORK_ERROR',
      }
    }

    return {
      title: `Request failed (${status})`,
      status,
      detail: error.message || 'An unexpected error occurred.',
      code: 'HTTP_ERROR',
    }
  }

  if (error instanceof Error) {
    return {
      title: 'Unexpected error',
      status: 0,
      detail: error.message,
      code: 'UNKNOWN_ERROR',
    }
  }

  return {
    title: 'Unexpected error',
    status: 0,
    detail: 'An unexpected error occurred.',
    code: 'UNKNOWN_ERROR',
  }
}
