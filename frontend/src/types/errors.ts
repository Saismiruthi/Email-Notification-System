export interface ApiErrorResponse {
  timestamp?: string
  status: number
  errorCode: string
  message: string
  path?: string
  fieldErrors?: Record<string, string>
}
