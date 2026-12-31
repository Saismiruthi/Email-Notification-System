import { Center, Paper, Table, Text, Title } from '@mantine/core'
import type { EmailHistoryItem } from '../../types/dashboard'
import { StatusBadge } from './StatusBadge'

function formatDate(value: string | null): string {
  if (!value) return '—'
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(value))
}

interface RecentEmailTableProps {
  emails: EmailHistoryItem[]
  onSelect: (email: EmailHistoryItem) => void
}

export function RecentEmailTable({ emails, onSelect }: RecentEmailTableProps) {
  return (
    <Paper withBorder bg="white" style={{ overflow: 'hidden' }}>
      <div style={{ padding: '20px clamp(16px, 4vw, 24px)', borderBottom: '1px solid #EAECF0' }}>
        <Title order={4}>Recent email activity</Title>
        <Text size="sm" c="dimmed">Latest 20 email records</Text>
      </div>
      {emails.length === 0 ? (
        <Center p="xl">
          <Text c="dimmed">No email records are available.</Text>
        </Center>
      ) : (
        <Table.ScrollContainer minWidth={850}>
          <Table striped highlightOnHover verticalSpacing="md" horizontalSpacing="lg">
            <Table.Thead>
              <Table.Tr>
                <Table.Th>Email ID</Table.Th>
                <Table.Th>Recipient</Table.Th>
                <Table.Th>Subject</Table.Th>
                <Table.Th>Status</Table.Th>
                <Table.Th>Attempts</Table.Th>
                <Table.Th>Created</Table.Th>
                <Table.Th>Sent</Table.Th>
              </Table.Tr>
            </Table.Thead>
            <Table.Tbody>
              {emails.map((email) => (
                <Table.Tr
                  key={email.id}
                  onClick={() => onSelect(email)}
                  style={{ cursor: 'pointer' }}
                  tabIndex={0}
                  onKeyDown={(event) => {
                    if (event.key === 'Enter' || event.key === ' ') onSelect(email)
                  }}
                  aria-label={`View email ${email.id}`}
                >
                  <Table.Td fw={600}>#{email.id}</Table.Td>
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
      )}
    </Paper>
  )
}
