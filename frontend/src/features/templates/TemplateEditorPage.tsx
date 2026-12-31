import {
  Alert,
  Badge,
  Button,
  Grid,
  Group,
  Paper,
  Skeleton,
  Stack,
  Text,
  Textarea,
  TextInput,
  Title,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AxiosError } from 'axios'
import { useEffect, useMemo, useState } from 'react'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { useNavigate, useParams } from 'react-router-dom'
import { z } from 'zod'
import {
  createTemplate,
  getTemplate,
  previewTemplate,
  updateTemplate,
} from '../../api/templates.api'
import { useAuth } from '../../auth/useAuth'
import type { ApiErrorResponse } from '../../types/errors'
import type { TemplateRequest } from '../../types/templates'
import { createSampleVariables, getTemplatePlaceholders } from './template-utils'

const schema = z.object({
  name: z.string().trim().min(1, 'Template name is required').max(100, 'Template name must not exceed 100 characters'),
  subject: z.string().trim().min(1, 'Email subject is required').max(255, 'Email subject must not exceed 255 characters'),
  htmlBody: z.string().trim().min(1, 'HTML email body is required'),
})

type FormValues = z.infer<typeof schema>

interface TemplateEditorPageProps {
  viewOnly?: boolean
}

export function TemplateEditorPage({ viewOnly = false }: TemplateEditorPageProps) {
  const { id } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { user } = useAuth()
  const templateId = id ? Number(id) : undefined
  const isEditing = templateId !== undefined
  const isAdmin = user?.role === 'ADMIN'
  const [variablesText, setVariablesText] = useState<string | null>(null)
  const [variableError, setVariableError] = useState('')
  const [preview, setPreview] = useState<{ subject: string; htmlBody: string } | null>(null)
  const [previewError, setPreviewError] = useState('')

  const templateQuery = useQuery({
    queryKey: ['templates', templateId],
    queryFn: () => getTemplate(templateId!),
    enabled: isEditing,
  })

  const form = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { name: '', subject: '', htmlBody: '' },
  })

  useEffect(() => {
    if (!templateQuery.data) return
    form.reset({
      name: templateQuery.data.name,
      subject: templateQuery.data.subject,
      htmlBody: templateQuery.data.htmlBody,
    })
  }, [form, templateQuery.data])

  const subject = useWatch({ control: form.control, name: 'subject' })
  const htmlBody = useWatch({ control: form.control, name: 'htmlBody' })
  const placeholders = useMemo(
    () => getTemplatePlaceholders(subject, htmlBody),
    [subject, htmlBody],
  )
  const sampleVariablesText = useMemo(
    () => JSON.stringify(createSampleVariables(placeholders), null, 2),
    [placeholders],
  )

  useEffect(() => {
    const handleBeforeUnload = (event: BeforeUnloadEvent) => {
      if (form.formState.isDirty && !viewOnly) {
        event.preventDefault()
        event.returnValue = ''
      }
    }
    window.addEventListener('beforeunload', handleBeforeUnload)
    return () => window.removeEventListener('beforeunload', handleBeforeUnload)
  }, [form.formState.isDirty, viewOnly])

  const saveMutation = useMutation({
    mutationFn: (values: TemplateRequest) =>
      isEditing
        ? updateTemplate(templateId!, values)
        : createTemplate(values),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['templates'] })
      notifications.show({
        title: isEditing ? 'Template updated' : 'Template created',
        message: isEditing
          ? 'Your template changes were saved.'
          : 'The email template was created successfully.',
        color: 'green',
      })
      navigate('/templates')
    },
    onError: (error: AxiosError<ApiErrorResponse>) => {
      notifications.show({
        title: 'Unable to save template',
        message: error.response?.data?.message ?? 'Check the form and try again.',
        color: 'red',
      })
    },
  })

  const previewMutation = useMutation({
    mutationFn: (variables: Record<string, unknown>) =>
      previewTemplate(templateId!, { variables }),
    onSuccess: (result) => {
      setPreview(result)
      setPreviewError('')
    },
    onError: (error: AxiosError<ApiErrorResponse>) => {
      setPreview(null)
      setPreviewError(error.response?.data?.message ?? 'Preview failed.')
    },
  })

  const onSubmit = (values: FormValues) => {
    saveMutation.mutate(values)
  }

  const runPreview = () => {
    setVariableError('')
    setPreviewError('')
    let variables: Record<string, unknown>
    try {
      variables = JSON.parse(variablesText ?? sampleVariablesText) as Record<string, unknown>
    } catch {
      setVariableError('Enter valid JSON variables.')
      return
    }
    if (!templateId) {
      setPreviewError('Save the template before requesting a backend preview.')
      return
    }
    previewMutation.mutate(variables)
  }

  if (templateQuery.isLoading) {
    return <Stack><Skeleton height={40} /><Skeleton height={500} /></Stack>
  }

  if (templateQuery.isError) {
    return (
      <Alert color="red" title="Unable to load template">
        <Button size="xs" variant="light" onClick={() => templateQuery.refetch()}>Retry</Button>
      </Alert>
    )
  }

  const readOnly = viewOnly || !isAdmin

  return (
    <Stack gap="lg">
      <Group justify="space-between" align="flex-start" wrap="wrap">
        <div>
          <Title order={2}>
            {viewOnly ? 'View Template' : isEditing ? 'Edit Template' : 'Create Template'}
          </Title>
          <Text c="dimmed">
            {viewOnly ? 'Review template content and preview variables.' : 'Build and preview a transactional email template.'}
          </Text>
        </div>
        <Button variant="default" onClick={() => navigate('/templates')} fullWidth>Back to templates</Button>
      </Group>

      {viewOnly && (
        <Alert color="blue" title="Read-only preview">
          Template content is available to review. Editing requires ADMIN permission.
        </Alert>
      )}

      <Grid>
        <Grid.Col span={{ base: 12, lg: 6 }}>
          <Paper withBorder p={{ base: 'sm', sm: 'lg' }}>
            <Stack>
              <Text fw={700}>Template content</Text>
              <form onSubmit={form.handleSubmit(onSubmit)} noValidate>
                <Stack>
                  <Controller
                    name="name"
                    control={form.control}
                    render={({ field, fieldState }) => (
                      <TextInput
                        {...field}
                        label="Template name"
                        error={fieldState.error?.message}
                        disabled={readOnly}
                        required
                      />
                    )}
                  />
                  <Controller
                    name="subject"
                    control={form.control}
                    render={({ field, fieldState }) => (
                      <TextInput
                        {...field}
                        label="Email subject"
                        error={fieldState.error?.message}
                        disabled={readOnly}
                        required
                      />
                    )}
                  />
                  <Controller
                    name="htmlBody"
                    control={form.control}
                    render={({ field, fieldState }) => (
                      <Textarea
                        {...field}
                        label="HTML email body"
                        minRows={14}
                        autosize
                        error={fieldState.error?.message}
                        disabled={readOnly}
                        required
                      />
                    )}
                  />
                  <div>
                    <Text size="sm" fw={600} mb="xs">Detected placeholders</Text>
                    {placeholders.length === 0 ? (
                      <Text size="sm" c="dimmed">No placeholders detected.</Text>
                    ) : (
                      <Group gap="xs">
                        {placeholders.map((placeholder) => (
                          <Badge key={placeholder} variant="light">{`{{${placeholder}}}`}</Badge>
                        ))}
                      </Group>
                    )}
                  </div>
                  {!readOnly && (
                    <Group justify="flex-end" wrap="wrap">
                      <Button type="submit" loading={saveMutation.isPending}>
                        {isEditing ? 'Save changes' : 'Create template'}
                      </Button>
                    </Group>
                  )}
                </Stack>
              </form>
            </Stack>
          </Paper>
        </Grid.Col>

        <Grid.Col span={{ base: 12, lg: 6 }}>
          <Paper withBorder p={{ base: 'sm', sm: 'lg' }}>
            <Stack>
              <Text fw={700}>Live email preview</Text>
              <Text size="sm" c="dimmed">
                Edit sample JSON variables, then request the backend-rendered preview.
              </Text>
              <Textarea
                label="Sample JSON variables"
                value={variablesText ?? sampleVariablesText}
                onChange={(event) => setVariablesText(event.currentTarget.value)}
                error={variableError}
                minRows={8}
                autosize
                styles={{ input: { fontFamily: 'monospace' } }}
              />
              <Button
                variant="light"
                onClick={runPreview}
                loading={previewMutation.isPending}
                disabled={!templateId}
              >
                Preview email
              </Button>
              {!templateId && (
                <Text size="xs" c="dimmed">Save the template before requesting a preview.</Text>
              )}
              {previewError && <Alert color="red">{previewError}</Alert>}
              {preview && (
                <Stack>
                  <Text fw={700}>{preview.subject}</Text>
                  <iframe
                    title="Template preview"
                    sandbox=""
                    srcDoc={preview.htmlBody}
                    style={{
                      width: '100%',
                      minHeight: 420,
                      border: '1px solid #EAECF0',
                      borderRadius: 8,
                      background: 'white',
                    }}
                  />
                </Stack>
              )}
            </Stack>
          </Paper>
        </Grid.Col>
      </Grid>
    </Stack>
  )
}
