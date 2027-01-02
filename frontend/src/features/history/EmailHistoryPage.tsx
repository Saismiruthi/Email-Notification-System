
import {
    Alert,
    Button,
    Drawer,
    Grid,
    Group,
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

import { useState } from 'react'
import { useSearchParams } from 'react-router-dom'

import {
    cancelEmail,
    getEmailDetail,
    getEmailHistoryCursor,
    retryEmail,
} from '../../api/emails.api'

import type { EmailStatus } from '../../types/emails'
import { StatusBadge } from '../dashboard/StatusBadge'

function formatDate(value: string | null): string {
    return value
        ? new Intl.DateTimeFormat(undefined, {
            dateStyle: 'medium',
            timeStyle: 'short',
        }).format(new Date(value))
        : '—'
}

export function EmailHistoryPage() {
    const [params] = useSearchParams()

    const [status, setStatus] = useState<EmailStatus | undefined>()
    const [recipient, setRecipient] = useState('')
    const [fromDate, setFromDate] = useState('')
    const [toDate, setToDate] = useState('')

    // Cursor pagination state
    const [cursor, setCursor] = useState<string | undefined>()
    const [previousCursors, setPreviousCursors] = useState<
        (string | undefined)[]
    >([])

    // Initialize the selected email from the URL without an effect.
    const [selectedId, setSelectedId] = useState<number | null>(() => {
        const emailId = Number(params.get('emailId'))

        return Number.isSafeInteger(emailId) && emailId > 0
            ? emailId
            : null
    })

    // Reset pagination whenever a filter changes.
    const resetPagination = () => {
        setCursor(undefined)
        setPreviousCursors([])
    }

    const historyQuery = useQuery({
        queryKey: [
            'emails',
            'history',
            {
                status,
                recipient,
                fromDate,
                toDate,
                cursor,
            },
        ],

        queryFn: () =>
            getEmailHistoryCursor({
                status,
                recipient: recipient || undefined,
                fromDate: fromDate
                    ? new Date(fromDate).toISOString()
                    : undefined,
                toDate: toDate
                    ? new Date(toDate).toISOString()
                    : undefined,
                cursor,
                size: 20,
            }),
    })

    const detailQuery = useQuery({
        queryKey: ['emails', 'detail', selectedId],
        queryFn: () => getEmailDetail(selectedId!),
        enabled: selectedId !== null,
    })

    const cancelMutation = useMutation({
        mutationFn: (id: number) => cancelEmail(id),
    })

    const retryMutation = useMutation({
        mutationFn: (id: number) => retryEmail(id),
    })

    const rows = historyQuery.data?.content ?? []
    const hasNext = historyQuery.data?.hasNext ?? false

    const clearFilters = () => {
        setStatus(undefined)
        setRecipient('')
        setFromDate('')
        setToDate('')
        resetPagination()
    }

    const applyFilters = () => {
        resetPagination()
        void historyQuery.refetch()
    }

    const goToNextPage = () => {
        const nextCursor = historyQuery.data?.nextCursor

        if (!nextCursor) return

        setPreviousCursors((previous) => [
            ...previous,
            cursor,
        ])

        setCursor(nextCursor)
    }

    const goToPreviousPage = () => {
        if (previousCursors.length === 0) return

        const previousCursor =
            previousCursors[previousCursors.length - 1]

        setPreviousCursors((previous) => previous.slice(0, -1))
        setCursor(previousCursor)
    }

    const refresh = () => {
        void historyQuery.refetch()

        if (selectedId !== null) {
            void detailQuery.refetch()
        }
    }

    // Render actions directly instead of memoizing JSX.
    const detail = detailQuery.data

    const detailActions = !detail
        ? null
        : detail.status === 'QUEUED'
            ? (
                <Button
                    size="xs"
                    color="red"
                    loading={cancelMutation.isPending}
                    onClick={() => cancelMutation.mutate(detail.id)}
                >
                    Cancel
                </Button>
            )
            : detail.status === 'FAILED'
                ? (
                    <Button
                        size="xs"
                        loading={retryMutation.isPending}
                        onClick={() => retryMutation.mutate(detail.id)}
                    >
                        Retry
                    </Button>
                )
                : null

    return (
        <Stack gap="lg">
            <Group justify="space-between" align="flex-start" wrap="wrap">
                <div>
                    <Title order={2}>Email History</Title>
                    <Text c="dimmed">
                        Search and inspect transactional email delivery.
                    </Text>
                </div>

                <Button
                    leftSection={<RefreshCw size={16} />}
                    variant="default"
                    onClick={refresh}
                    fullWidth
                >
                    Refresh
                </Button>
            </Group>

            <Paper withBorder p="md">
                <Grid align="flex-end">
                    <Grid.Col span={{ base: 12, sm: 6, md: 4 }}>
                        <TextInput
                            label="Recipient"
                            value={recipient}
                            onChange={(event) => {
                                setRecipient(event.currentTarget.value)
                                resetPagination()
                            }}
                        />
                    </Grid.Col>

                    <Grid.Col span={{ base: 12, sm: 6, md: 4 }}>
                        <Select
                            label="Status"
                            value={status ?? ''}
                            onChange={(value) => {
                                setStatus(
                                    value ? (value as EmailStatus) : undefined,
                                )
                                resetPagination()
                            }}
                            data={[
                                'QUEUED',
                                'PROCESSING',
                                'SENT',
                                'FAILED',
                                'CANCELLED',
                            ]}
                            clearable
                        />
                    </Grid.Col>

                    <Grid.Col span={{ base: 12, sm: 6, md: 4 }}>
                        <TextInput
                            label="From"
                            type="date"
                            value={fromDate}
                            onChange={(event) => {
                                setFromDate(event.currentTarget.value)
                                resetPagination()
                            }}
                        />
                    </Grid.Col>

                    <Grid.Col span={{ base: 12, sm: 6, md: 4 }}>
                        <TextInput
                            label="To"
                            type="date"
                            value={toDate}
                            onChange={(event) => {
                                setToDate(event.currentTarget.value)
                                resetPagination()
                            }}
                        />
                    </Grid.Col>

                    <Grid.Col span={{ base: 12, sm: 6, md: 4 }}>
                        <Button fullWidth onClick={applyFilters}>
                            Apply filters
                        </Button>
                    </Grid.Col>

                    <Grid.Col span={{ base: 12, sm: 6, md: 4 }}>
                        <Button
                            fullWidth
                            variant="default"
                            onClick={clearFilters}
                        >
                            Clear
                        </Button>
                    </Grid.Col>
                </Grid>
            </Paper>

            {historyQuery.isLoading ? (
                <Skeleton height={420} />
            ) : historyQuery.isError ? (
                <Alert color="red" title="Unable to load email history">
                    <Button
                        size="xs"
                        onClick={() => void historyQuery.refetch()}
                    >
                        Retry
                    </Button>
                </Alert>
            ) : rows.length === 0 ? (
                <Paper withBorder p="xl" ta="center">
                    <Text c="dimmed">
                        No email records match the selected filters.
                    </Text>
                </Paper>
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
                                        <Table.Td>
                                            <StatusBadge status={email.status} />
                                        </Table.Td>
                                        <Table.Td>{email.attemptCount}</Table.Td>
                                        <Table.Td>
                                            {formatDate(email.createdAt)}
                                        </Table.Td>
                                        <Table.Td>
                                            {formatDate(email.sentAt)}
                                        </Table.Td>
                                    </Table.Tr>
                                ))}
                            </Table.Tbody>
                        </Table>
                    </Table.ScrollContainer>

                    {/* Cursor pagination controls */}
                    <Group justify="center" p="md">
                        <Button
                            variant="default"
                            disabled={previousCursors.length === 0}
                            onClick={goToPreviousPage}
                        >
                            Previous
                        </Button>

                        <Text size="sm" c="dimmed">
                            Page {previousCursors.length + 1}
                        </Text>

                        <Button
                            disabled={!hasNext || !historyQuery.data?.nextCursor}
                            onClick={goToNextPage}
                        >
                            Next
                        </Button>
                    </Group>
                </Paper>
            )}

            <Drawer
                opened={selectedId !== null}
                onClose={() => setSelectedId(null)}
                title="Email details"
                position="right"
                size="lg"
                closeButtonProps={{
                    'aria-label': 'Close email details',
                }}
                p={{ base: 'md', sm: 'lg' }}
            >
                {detailQuery.isLoading && (
                    <Skeleton height={400} />
                )}

                {detailQuery.isError && (
                    <Alert color="red">
                        Unable to load email details.
                    </Alert>
                )}

                {detail && (
                    <Stack>
                        <Title order={3}>
                            {detail.subject}
                        </Title>

                        <StatusBadge status={detail.status} />

                        <Text>
                            <strong>Recipient:</strong>{' '}
                            {detail.recipient}
                        </Text>

                        <Text>
                            <strong>Attempts:</strong>{' '}
                            {detail.attemptCount}
                        </Text>

                        <Text>
                            <strong>Retry count:</strong>{' '}
                            {detail.retryCount}
                        </Text>

                        <Text>
                            <strong>Created:</strong>{' '}
                            {formatDate(detail.createdAt)}
                        </Text>

                        <Text>
                            <strong>Updated:</strong>{' '}
                            {formatDate(detail.updatedAt)}
                        </Text>

                        <Text>
                            <strong>Sent:</strong>{' '}
                            {formatDate(detail.sentAt)}
                        </Text>

                        {detail.lastError && (
                            <Alert color="red" title="Last error">
                                {detail.lastError}
                            </Alert>
                        )}

                        <iframe
                            title="Rendered email body"
                            sandbox=""
                            srcDoc={detail.renderedBody}
                            style={{
                                width: '100%',
                                minHeight: 360,
                                border: '1px solid #EAECF0',
                                borderRadius: 8,
                            }}
                        />

                        {detailActions}
                    </Stack>
                )}
            </Drawer>
        </Stack>
    )
}
