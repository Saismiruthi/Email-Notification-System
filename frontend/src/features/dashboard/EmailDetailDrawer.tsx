import { Alert, Drawer, Skeleton, Stack, Text, Title } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'
import { getEmailDetail } from '../../api/dashboard.api'
import type { EmailHistoryItem } from '../../types/dashboard'
import { StatusBadge } from './StatusBadge'

interface EmailDetailDrawerProps {
  email: EmailHistoryItem | null
  onClose: () => void
}

export function EmailDetailDrawer({ email, onClose }: EmailDetailDrawerProps) {
  const query = useQuery({
    queryKey: ['emails', 'detail', email?.id],
    queryFn: () => getEmailDetail(email!.id),
    enabled: email !== null,
  })

  return (
    <Drawer opened={email !== null} onClose={onClose} title="Email details" position="right" size="lg">
      {query.isLoading && <Stack><Skeleton h={24} /><Skeleton h={120} /></Stack>}
      {query.isError && <Alert color="red">Unable to load email details.</Alert>}
      {query.data && (
        <Stack gap="lg">
          <div>
            <Text size="sm" c="dimmed">Email #{query.data.id}</Text>
            <Title order={3}>{query.data.subject}</Title>
          </div>
          <StatusBadge status={query.data.status} />
          <Text><strong>Recipient:</strong> {query.data.recipient}</Text>
          <Text><strong>Attempts:</strong> {query.data.attemptCount}</Text>
          <Text><strong>Retry count:</strong> {query.data.retryCount}</Text>
          {query.data.lastError && (
            <Alert color="red" title="Last error">{query.data.lastError}</Alert>
          )}
          <div>
            <Text fw={600} mb="xs">Rendered body</Text>
            <iframe
              title="Rendered email body"
              sandbox=""
              srcDoc={query.data.renderedBody}
              style={{
                width: '100%',
                minHeight: 320,
                border: '1px solid #EAECF0',
                borderRadius: 8,
                background: 'white',
              }}
            />
          </div>
        </Stack>
      )}
    </Drawer>
  )
}
