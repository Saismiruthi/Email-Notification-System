import {
  Alert,
  Button,
  Grid,
  Modal,
  Paper,
  Select,
  Stack,
  Text,
  TextInput,
  Title,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery } from '@tanstack/react-query'
import { AxiosError } from 'axios'
import { useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { getTemplates, previewTemplate } from '../../api/templates.api'
import { sendEmail } from '../../api/emails.api'
import type { ApiErrorResponse } from '../../types/errors'
import { getTemplatePlaceholders } from '../templates/template-utils'

export function SendEmailPage() {
  const navigate = useNavigate()
  const [templateId, setTemplateId] = useState<string | null>(null)
  const [recipient, setRecipient] = useState('')
  const [variables, setVariables] = useState<Record<string, string>>({})
  const [preview, setPreview] = useState<{ subject: string; htmlBody: string } | null>(null)
  const [confirmOpen, setConfirmOpen] = useState(false)
  const [sentId, setSentId] = useState<number | null>(null)
  const templatesQuery = useQuery({ queryKey: ['templates'], queryFn: getTemplates })
  const selectedTemplate = templatesQuery.data?.find((template) => template.id === Number(templateId))
  const placeholders = useMemo(
    () => selectedTemplate
      ? getTemplatePlaceholders(selectedTemplate.subject, selectedTemplate.htmlBody)
      : [],
    [selectedTemplate],
  )

  const previewMutation = useMutation({
    mutationFn: () =>
      previewTemplate(Number(templateId), { variables }),
    onSuccess: (result) => setPreview(result),
    onError: (error: AxiosError<ApiErrorResponse>) =>
      notifications.show({
        title: 'Preview failed',
        message: error.response?.data?.message ?? 'Unable to preview this email.',
        color: 'red',
      }),
  })

  const sendMutation = useMutation({
    mutationFn: () => sendEmail({
      recipient,
      templateId: Number(templateId),
      variables,
    }),
    onSuccess: (result) => {
      setSentId(result.id)
      setConfirmOpen(false)
      notifications.show({
        title: 'Email queued',
        message: `Email #${result.id} was accepted with status ${result.status}.`,
        color: 'green',
      })
    },
    onError: (error: AxiosError<ApiErrorResponse>) => {
      setConfirmOpen(false)
      notifications.show({
        title: 'Email not sent',
        message: error.response?.data?.message ?? 'Unable to submit the email.',
        color: 'red',
      })
    },
  })

  const missingVariables = placeholders.filter((name) => !variables[name]?.trim())
  const canPreview = Boolean(
    templateId && recipient && !missingVariables.length && selectedTemplate,
  )

  const handleTemplateChange = (value: string | null) => {
    setTemplateId(value)
    setPreview(null)
    setSentId(null)
    const nextTemplate = templatesQuery.data?.find(
      (template) => template.id === Number(value),
    )
    const nextPlaceholders = nextTemplate
      ? getTemplatePlaceholders(nextTemplate.subject, nextTemplate.htmlBody)
      : []
    setVariables(Object.fromEntries(
      nextPlaceholders.map((name) => [name, '']),
    ))
  }

  return (
    <Stack gap="lg">
      <div>
        <Title order={2}>Send Email</Title>
        <Text c="dimmed">Prepare and queue a transactional email for delivery.</Text>
      </div>

      {sentId && (
        <Alert color="green" title="Email queued">
          Email #{sentId} was accepted. Delivery status is not yet confirmed.
          <Button mt="xs" size="xs" onClick={() => navigate(`/history?emailId=${sentId}`)}>
            View history
          </Button>
        </Alert>
      )}

      <Grid>
        <Grid.Col span={{ base: 12, lg: 6 }}>
          <Paper withBorder p={{ base: 'sm', sm: 'lg' }}>
            <Stack>
              <Select
                label="Template"
                placeholder="Select a template"
                value={templateId}
                onChange={handleTemplateChange}
                data={(templatesQuery.data ?? []).map((template) => ({
                  value: String(template.id),
                  label: template.name,
                }))}
                loading={templatesQuery.isLoading}
                error={templatesQuery.isError ? 'Unable to load templates' : undefined}
              />
              {!templatesQuery.isLoading
                && !templatesQuery.isError
                && templatesQuery.data?.length === 0 && (
                  <Alert color="yellow">
                    No templates are available. Create a template before sending email.
                  </Alert>
                )}
              <TextInput
                label="Recipient email"
                type="email"
                value={recipient}
                onChange={(event) => {
                  const value = event.currentTarget.value
                  setRecipient(value)
                }}
                required
              />
              {selectedTemplate && (
                <Text size="sm"><strong>Subject:</strong> {selectedTemplate.subject}</Text>
              )}
              {placeholders.map((name) => (
                <TextInput
                  key={name}
                  label={`Variable: ${name}`}
                  value={variables[name] ?? ''}
                  onChange={(event) => {
                    const value = event.currentTarget.value
                    setVariables((current) => ({
                      ...current,
                      [name]: value,
                    }))
                  }}
                  required
                />
              ))}
              {missingVariables.length > 0 && (
                <Alert color="yellow">Missing variables: {missingVariables.join(', ')}</Alert>
              )}
              <GroupActions
                canPreview={Boolean(canPreview)}
                previewLoading={previewMutation.isPending}
                onPreview={() => previewMutation.mutate()}
                onSend={() => {
                  if (canPreview) setConfirmOpen(true)
                }}
                sendDisabled={!canPreview || sendMutation.isPending}
              />
            </Stack>
          </Paper>
        </Grid.Col>
        <Grid.Col span={{ base: 12, lg: 6 }}>
          <Paper withBorder p={{ base: 'sm', sm: 'lg' }}>
            <Text fw={700} mb="sm">Email preview</Text>
            {preview ? (
              <Stack>
                <Text fw={600}>{preview.subject}</Text>
                <iframe
                  title="Email preview"
                  sandbox=""
                  srcDoc={preview.htmlBody}
                  style={{ width: '100%', minHeight: 420, border: '1px solid #EAECF0', borderRadius: 8 }}
                />
              </Stack>
            ) : (
              <Text c="dimmed">Complete the required fields and preview the email.</Text>
            )}
          </Paper>
        </Grid.Col>
      </Grid>

      <Modal
        opened={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        title="Confirm email send"
        centered
        size="lg"
        p={{ base: 'md', sm: 'lg' }}
      >
        <Text>Send this email to <strong>{recipient}</strong> using {selectedTemplate?.name}?</Text>
        <Stack mt="xl">
          <Button loading={sendMutation.isPending} onClick={() => sendMutation.mutate()}>
            Confirm and send
          </Button>
          <Button variant="default" onClick={() => setConfirmOpen(false)}>Cancel</Button>
        </Stack>
      </Modal>
    </Stack>
  )
}

function GroupActions({
  canPreview,
  previewLoading,
  onPreview,
  onSend,
  sendDisabled,
}: {
  canPreview: boolean
  previewLoading: boolean
  onPreview: () => void
  onSend: () => void
  sendDisabled: boolean
}) {
  return (
    <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap' }}>
      <Button variant="light" disabled={!canPreview} loading={previewLoading} onClick={onPreview}>
        Preview email
      </Button>
      <Button disabled={sendDisabled} onClick={onSend}>
        Send email
      </Button>
    </div>
  )
}
