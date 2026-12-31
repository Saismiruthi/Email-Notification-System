import {
  Alert,
  Button,
  Card,
  Grid,
  Group,
  Skeleton,
  Stack,
  Text,
  TextInput,
  Title,
  ActionIcon,
  Modal,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AxiosError } from 'axios'
import { Eye, Pencil, Plus, Search, Trash2 } from 'lucide-react'
import { useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { deleteTemplate, getTemplates } from '../../api/templates.api'
import { useAuth } from '../../auth/useAuth'
import type { ApiErrorResponse } from '../../types/errors'
import type { Template } from '../../types/templates'

function formatDate(value: string): string {
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(value))
}

export function TemplateListPage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { user } = useAuth()
  const [search, setSearch] = useState('')
  const [deleteTarget, setDeleteTarget] = useState<Template | null>(null)
  const isAdmin = user?.role === 'ADMIN'

  const templatesQuery = useQuery({
    queryKey: ['templates'],
    queryFn: getTemplates,
  })

  const deleteMutation = useMutation({
    mutationFn: (id: number) => deleteTemplate(id),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['templates'] })
      notifications.show({
        title: 'Template deleted',
        message: 'The template was deleted successfully.',
        color: 'green',
      })
      setDeleteTarget(null)
    },
    onError: (error: AxiosError<ApiErrorResponse>) => {
      const status = error.response?.status
      notifications.show({
        title: status === 409 ? 'Template cannot be deleted' : 'Delete failed',
        message: status === 409
          ? 'This template has been used by sent emails and cannot be deleted.'
          : error.response?.data?.message ?? 'Unable to delete the template.',
        color: 'red',
      })
    },
  })

  const filteredTemplates = useMemo(() => {
    const normalized = search.trim().toLowerCase()
    if (!normalized) return templatesQuery.data ?? []
    return (templatesQuery.data ?? []).filter((template) =>
      template.name.toLowerCase().includes(normalized)
      || template.subject.toLowerCase().includes(normalized),
    )
  }, [search, templatesQuery.data])

  return (
    <Stack gap="lg">
      <Group justify="space-between" align="flex-start" wrap="wrap">
        <div>
          <Title order={2}>Email Templates</Title>
          <Text c="dimmed">Create and manage reusable transactional email templates.</Text>
        </div>
        {isAdmin && (
          <Button leftSection={<Plus size={16} />} onClick={() => navigate('/templates/new')} fullWidth>
            Create Template
          </Button>
        )}
      </Group>

      <TextInput
        placeholder="Search by name or subject"
        leftSection={<Search size={16} />}
        value={search}
        onChange={(event) => setSearch(event.currentTarget.value)}
      />

      {templatesQuery.isLoading ? (
        <Grid>
          {Array.from({ length: 6 }).map((_, index) => (
            <Grid.Col key={index} span={{ base: 12, md: 6, lg: 4 }}>
              <Skeleton height={180} />
            </Grid.Col>
          ))}
        </Grid>
      ) : templatesQuery.isError ? (
        <Alert
          color="red"
          title="Unable to load templates"
          withCloseButton={false}
        >
          <Button size="xs" variant="light" onClick={() => templatesQuery.refetch()}>
            Retry
          </Button>
        </Alert>
      ) : filteredTemplates.length === 0 ? (
        <Card withBorder p="xl" ta="center">
          <Text fw={600}>No templates found</Text>
          <Text c="dimmed" mt={4}>
            {search ? 'Try a different search term.' : 'Create the first email template to get started.'}
          </Text>
          {isAdmin && !search && (
            <Button mt="md" onClick={() => navigate('/templates/new')}>Create Template</Button>
          )}
        </Card>
      ) : (
        <Grid>
          {filteredTemplates.map((template) => (
            <Grid.Col key={template.id} span={{ base: 12, md: 6, lg: 4 }}>
              <Card withBorder p="lg" h="100%">
                <Stack justify="space-between" h="100%">
                  <div>
                    <Text fw={700} size="lg">{template.name}</Text>
                    <Text c="dimmed" size="sm" mt={4} lineClamp={2}>{template.subject}</Text>
                    <Text size="xs" c="dimmed" mt="md">Created {formatDate(template.createdAt)}</Text>
                    <Text size="xs" c="dimmed">Updated {formatDate(template.updatedAt)}</Text>
                  </div>
                  <Group justify="flex-end" mt="md">
                    <ActionIcon
                      variant="light"
                      aria-label={`View ${template.name}`}
                      onClick={() => navigate(`/templates/${template.id}`)}
                    >
                      <Eye size={17} />
                    </ActionIcon>
                    {isAdmin && (
                      <>
                        <ActionIcon
                          variant="light"
                          aria-label={`Edit ${template.name}`}
                          onClick={() => navigate(`/templates/${template.id}/edit`)}
                        >
                          <Pencil size={17} />
                        </ActionIcon>
                        <ActionIcon
                          variant="light"
                          color="red"
                          aria-label={`Delete ${template.name}`}
                          onClick={() => setDeleteTarget(template)}
                        >
                          <Trash2 size={17} />
                        </ActionIcon>
                      </>
                    )}
                  </Group>
                </Stack>
              </Card>
            </Grid.Col>
          ))}
        </Grid>
      )}

      <Modal
        opened={deleteTarget !== null}
        onClose={() => setDeleteTarget(null)}
        title="Delete template?"
        centered
        withinPortal
      >
        <Text>
          Delete <strong>{deleteTarget?.name}</strong>? This action cannot be undone.
        </Text>
        <Group justify="flex-end" mt="xl" wrap="wrap">
          <Button variant="default" onClick={() => setDeleteTarget(null)}>Cancel</Button>
          <Button
            color="red"
            loading={deleteMutation.isPending}
            onClick={() => deleteTarget && deleteMutation.mutate(deleteTarget.id)}
          >
            Delete
          </Button>
        </Group>
      </Modal>
    </Stack>
  )
}
