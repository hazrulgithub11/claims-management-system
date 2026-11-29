import { api } from '@/lib/api'
import type {
  LoginRequest,
  LoginResponse,
  RegisterRequest,
  User,
} from '@/features/auth/types'

export async function loginRequest(
  payload: LoginRequest,
): Promise<LoginResponse> {
  const { data } = await api.post<LoginResponse>('/auth/login', payload)
  return data
}

export async function registerRequest(
  payload: RegisterRequest,
): Promise<User> {
  const { data } = await api.post<User>('/auth/register', payload)
  return data
}

export async function fetchMe(): Promise<User> {
  const { data } = await api.get<User>('/auth/me')
  return data
}
