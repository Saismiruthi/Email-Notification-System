import {
  Alert,
  Button,
  Drawer,
  Grid,
  Group,
  Pagination,
  Paper,
  Select,
  Skeleton,
  Stack,
  Table,
  Text,
  TextInput,
  Title,
} from '@mantine/core'
import { useMutation, useQuery } from '@tanstack/react-query'
import { RefreshCw } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import {
  cancelEmail,
  getEmailDetail,
  getEmailHistory,
  retryEmail,
} from '../../api/emails.api'
import type { EmailStatus } from '../../types/emails'
import { StatusBadge } from '../dashboard/StatusBadge'

function formatDate(value: string | null): string {
  return value
    ? new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))
    : '—'
}

export function EmailHistoryPage() {
  const [params] = useSearchParams()
  const [status, setStatus] = useState<EmailStatus | undefined>()
  const [recipient, setRecipient] = useState('')
  const [fromDate, setFromDate] = useState('')
  const [toDate, setToDate] = useState('')
  const [page, setPage] = useState(1)
  const [selectedId, setSelectedId] = useState<number | null>(null)
  const initialEmailId = Number(params.get('emailId'))

  useEffect(() => {
    if (initialEmailId > 0) setSelectedId(initialEmailId)
  }, [initialEmailId])

  const historyQuery = useQuery({
    queryKey: ['emails', 'history', { status, recipient, fromDate, toDate, page }],
    queryFn: () => getEmailHistory({
      status,
      recipient: recipient || undefined,
      fromDate: fromDate ? new Date(fromDate).toISOString() : undefined,
      toDate: toDate ? new Date(toDate).toISOString() : undefined,
      page: page - 1,
      size: 20,
    }),
  })

  const detailQuery = useQuery({
    queryKey: ['emails', 'detail', selectedId],
    queryFn: () => getEmailDetail(selectedId!),
    enabled: selectedId !== null,
  })

  const cancelMutation = useMutation({ mutationFn: (id: number) => cancelEmail(id) })
  const retryMutation = useMutation({ mutationFn: (id: number) => retryEmail(id) })

  const rows = historyQuery.data?.content ?? []
  const totalPages = historyQuery.data?.page.totalPages ?? 0

  const clearFilters = () => {
    setStatus(undefined)
    setRecipient('')
    setFromDate('')
    setToDate('')
    setPage(1)
  }

  const refresh = () => {
    historyQuery.refetch()
    if (selectedId) detailQuery.refetch()
  }

  const detailActions = useMemo(() => {
    if (!detailQuery.data) return null
    return detailQuery.data.status === 'QUEUED'
      ? <Button size="xs" color="red" loading={cancelMutation.isPending} onClick={() => cancelMutation.mutate(detailQuery.data.id)}>Cancel</Button>
      : detailQuery.data.status === 'FAILED'
        ? <Button size="xs" loading={retryMutation.isPending} onClick={() => retryMutation.mutate(detailQuery.data.id)}>Retry</Button>
        : null
  }, [cancelMutation.isPending, detailQuery.data, retryMutation.isPending])

  return (
    <Stack gap="lg">
      <Group justify="space-between" align="flex-start" wrap="wrap">
        <div>
          <Title order={2}>Email History</Title>
          <Text c="dimmed">Search and inspect transactional email delivery.</Text>
        </div>
        <Button leftSection={<RefreshCw size={16} />} variant="default" onClick={refresh} fullWidth>
          Refresh
        </Button>
      </Group>

      <Paper withBorder p="md">
        <Grid align="flex-end">
          <Grid.Col span={{ base: 12, sm: 6, md: 4 }}>
            <TextInput label="Recipient" value={recipient} onChange={(event) => setRecipient(event.currentTarget.value)} />
          </Grid.Col>
          <Grid.Col span={{ base: 12, sm: 6, md: 4 }}>
            <Select
              label="Status"
              value={status ?? ''}
              onChange={(value) => setStatus(value ? value as EmailStatus : undefined)}
              data={['QUEUED', 'PROCESSING', 'SENT', 'FAILED', 'CANCELLED']}
              clearable
            />
          </Grid.Col>
          <Grid.Col span={{ base: 12, sm: 6, md: 4 }}>
            <TextInput label="From" type="date" value={fromDate} onChange={(event) => setFromDate(event.currentTarget.value)} />
          </Grid.Col>
          <Grid.Col span={{ base: 12, sm: 6, md: 4 }}>
            <TextInput label="To" type="date" value={toDate} onChange={(event) => setToDate(event.currentTarget.value)} />
          </Grid.Col>
          <Grid.Col span={{ base: 12, sm: 6, md: 4 }}>
            <Button fullWidth onClick={() => setPage(1)}>Apply filters</Button>
          </Grid.Col>
          <Grid.Col span={{ base: 12, sm: 6, md: 4 }}>
            <Button fullWidth variant="default" onClick={clearFilters}>Clear</Button>
          </Grid.Col>
        </Grid>
      </Paper>

      {historyQuery.isLoading ? (
        <Skeleton height={420} />
      ) : historyQuery.isError ? (
        <Alert color="red" title="Unable to load email history">
          <Button size="xs" onClick={() => historyQuery.refetch()}>Retry</Button>
        </Alert>
      ) : rows.length === 0 ? (
        <Paper withBorder p="xl" ta="center"><Text c="dimmed">No email records match the selected filters.</Text></Paper>
      ) : (
        <Paper withBorder>
          <Table.ScrollContainer minWidth={900}>
            <Table striped highlightOnHover>
              <Table.Thead>
                <Table.Tr>
                  <Table.Th>ID</Table.Th>
                  <Table.Th>Recipient</Table.Th>
                  <Table.Th>Subject</Table.Th>
                  <Table.Th>Status</Table.Th>
                  <Table.Th>Attempts</Table.Th>
                  <Table.Th>Created</Table.Th>
                  <Table.Th>Sent</Table.Th>
                </Table.Tr>
              </Table.Thead>
              <Table.Tbody>
                {rows.map((email) => (
                  <Table.Tr
                    key={email.id}
                    onClick={() => setSelectedId(email.id)}
                    style={{ cursor: 'pointer' }}
                    aria-label={`View email ${email.id}`}
                  >
                    <Table.Td>#{email.id}</Table.Td>
                    <Table.Td>{email.recipient}</Table.Td>
                    <Table.Td>{email.subject}</Table.Td>
                    <Table.Td><StatusBadge status={email.status} /></Table.Td>
                    <Table.Td>{email.attemptCount}</Table.Td>
                    <Table.Td>{formatDate(email.createdAt)}</Table.Td>
                    <Table.Td>{formatDate(email.sentAt)}</Table.Td>
                  </Table.Tr>
                ))}
              </Table.Tbody>
            </Table>
          </Table.ScrollContainer>
          {totalPages > 1 && (
            <Group justify="center" p="md">
              <Pagination value={page} onChange={setPage} total={totalPages} />
            </Group>
          )}
        </Paper>
      )}

      <Drawer
        opened={selectedId !== null}
        onClose={() => setSelectedId(null)}
        title="Email details"
        position="right"
        size="lg"
        p={{ base: 'md', sm: 'lg' }}
      >
        {detailQuery.isLoading && <Skeleton height={400} />}
        {detailQuery.isError && <Alert color="red">Unable to load email details.</Alert>}
        {detailQuery.data && (
          <Stack>
            <Title order={3}>{detailQuery.data.subject}</Title>
            <StatusBadge status={detailQuery.data.status} />
            <Text><strong>Recipient:</strong> {detailQuery.data.recipient}</Text>
            <Text><strong>Attempts:</strong> {detailQuery.data.attemptCount}</Text>
            <Text><strong>Retry count:</strong> {detailQuery.data.retryCount}</Text>
            <Text><strong>Created:</strong> {formatDate(detailQuery.data.createdAt)}</Text>
            <Text><strong>Updated:</strong> {formatDate(detailQuery.data.updatedAt)}</Text>
            <Text><strong>Sent:</strong> {formatDate(detailQuery.data.sentAt)}</Text>
            {detailQuery.data.lastError && <Alert color="red" title="Last error">{detailQuery.data.lastError}</Alert>}
            <iframe
              title="Rendered email body"
              sandbox=""
              srcDoc={detailQuery.data.renderedBody}
              style={{ width: '100%', minHeight: 360, border: '1px solid #EAECF0', borderRadius: 8 }}
            />
            {detailActions}
          </Stack>
        )}
      </Drawer>
    </Stack>
  )
}
