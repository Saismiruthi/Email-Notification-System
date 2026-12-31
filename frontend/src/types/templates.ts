export interface Template {
  id: number
  name: string
  subject: string
  htmlBody: string
  createdAt: string
  updatedAt: string
}

export interface TemplateRequest {
  name: string
  subject: string
  htmlBody: string
}

export interface TemplatePreviewRequest {
  variables: Record<string, unknown>
}

export interface TemplatePreview {
  subject: string
  htmlBody: string
}
