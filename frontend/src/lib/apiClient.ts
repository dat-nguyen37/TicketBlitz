import type { ApiResponse } from '../types/api';

const TOKEN_STORAGE_KEY = 'ticketblitz_access_token';
const USER_STORAGE_KEY = 'ticketblitz_user';

export class ApiError extends Error {
  status: number;
  errorCode?: string;

  constructor(message: string, status: number, errorCode?: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.errorCode = errorCode;
  }
}

export function getStoredToken(): string | null {
  return localStorage.getItem(TOKEN_STORAGE_KEY);
}

export function setStoredSession(token: string, userJson: string): void {
  localStorage.setItem(TOKEN_STORAGE_KEY, token);
  localStorage.setItem(USER_STORAGE_KEY, userJson);
}

export function clearStoredSession(): void {
  localStorage.removeItem(TOKEN_STORAGE_KEY);
  localStorage.removeItem(USER_STORAGE_KEY);
}

export function getStoredUserRaw(): string | null {
  return localStorage.getItem(USER_STORAGE_KEY);
}

const API_BASE = import.meta.env.VITE_API_BASE_URL || '';

export async function apiRequest<T>(
  path: string,
  options: RequestInit = {}
): Promise<T> {
  const token = getStoredToken();
  const headers = new Headers(options.headers || {});
  if (!headers.has('Content-Type') && options.body) {
    headers.set('Content-Type', 'application/json');
  }
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
  });

  let payload: ApiResponse<T> | null = null;
  try {
    payload = (await response.json()) as ApiResponse<T>;
  } catch {
    // Non-JSON response fallback
  }

  if (!response.ok || (payload && !payload.success)) {
    const message = payload?.message || `Yêu cầu thất bại (${response.status})`;
    throw new ApiError(message, response.status, payload?.errorCode);
  }

  if (!payload) {
    return undefined as T;
  }

  return payload.data;
}
