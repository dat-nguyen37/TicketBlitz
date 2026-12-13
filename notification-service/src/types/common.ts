export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data?: T;
  errorCode?: string;
  traceId?: string;
  timestamp: string;
}

export function buildPageResponse<T>(
  items: T[],
  page: number,
  size: number,
  totalElements: number
): PageResponse<T> {
  const safeSize = Math.max(1, size);
  const totalPages = Math.ceil(totalElements / safeSize);
  return {
    items,
    page,
    size: safeSize,
    totalElements,
    totalPages,
    hasNext: page + 1 < totalPages,
  };
}

export function okResponse<T>(data: T, message = 'Success', traceId?: string): ApiResponse<T> {
  return {
    success: true,
    message,
    data,
    traceId,
    timestamp: new Date().toISOString(),
  };
}

export function errorResponse(
  errorCode: string,
  message: string,
  traceId?: string
): ApiResponse<never> {
  return {
    success: false,
    errorCode,
    message,
    traceId,
    timestamp: new Date().toISOString(),
  };
}
