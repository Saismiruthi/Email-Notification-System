import {
  Alert,
  Button,
  Card,
  Group,
  Modal,
  Skeleton,
  Stack,
  Text,
  Title,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { RefreshCw } from 'lucide-react'
import { useState } from 'react'
import { getDeadLetters, replayDeadLetter } from '../../api/dlq.api'
import type { DeadLetter } from '../../types/dlq'

export function DlqPage() {
  const queryClient = useQueryClient()
  const [selected, setSelected] = useState<DeadLetter | null>(null)
  const [confirmTarget, setConfirmTarget] = useState<DeadLetter | null>(null)
  const query = useQuery({ queryKey: ['dlq'], queryFn: getDeadLetters })
  const replayMutation = useMutation({
    mutationFn: (id: number) => replayDeadLetter(id),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['dlq'] })
      setConfirmTarget(null)
      notifications.show({ title: 'Replay requested', message: 'The DLQ message replay was accepted.', color: 'green' })
    },
    onError: () => {
      setConfirmTarget(null)
      notifications.show({ title: 'Replay failed', message: 'The DLQ replay request failed.', color: 'red' })
    },
  })

  return (
    <Stack gap="lg">
      <Group justify="space-between" wrap="wrap">
        <div>
          <Title order={2}>Dead Letter Queue</Title>
          <Text c="dimmed">Inspect exhausted email messages and replay failures.</Text>
        </div>
        <Button leftSection={<RefreshCw size={16} />} variant="default" onClick={() => query.refetch()} fullWidth>
          Refresh
        </Button>
      </Group>

      {query.isLoading ? (
        <Skeleton height={320} />
      ) : query.isError ? (
        <Alert color="red" title="Unable to load DLQ">
          <Button size="xs" onClick={() => query.refetch()}>Retry</Button>
        </Alert>
      ) : query.data?.length === 0 ? (
        <Card withBorder p="xl" ta="center"><Text c="dimmed">No dead-lettered messages.</Text></Card>
      ) : (
        query.data?.map((item) => (
          <Card key={item.id} withBorder p="lg">
            <Group justify="space-between" align="flex-start" wrap="wrap">
              <div>
                <Text fw={700}>Email #{item.emailMessageId}</Text>
                <Text size="sm" c="dimmed">{item.failureReason}</Text>
                <Text size="xs" c="dimmed" mt="xs">Replay count: {item.replayCount}</Text>
              </div>
              <Group wrap="wrap">
                <Button variant="light" onClick={() => setSelected(item)}>View details</Button>
                <Button onClick={() => setConfirmTarget(item)}>Replay</Button>
              </Group>
            </Group>
          </Card>
        ))
      )}

      <Modal opened={confirmTarget !== null} onClose={() => setConfirmTarget(null)} title="Replay DLQ message?" centered size="lg">
        <Text>Replay email #{confirmTarget?.emailMessageId}? This creates a new controlled processing attempt.</Text>
        <Group justify="flex-end" mt="xl" wrap="wrap">
          <Button variant="default" onClick={() => setConfirmTarget(null)}>Cancel</Button>
          <Button loading={replayMutation.isPending} onClick={() => confirmTarget && replayMutation.mutate(confirmTarget.id)}>
            Confirm replay
          </Button>
        </Group>
      </Modal>

      <Modal opened={selected !== null} onClose={() => setSelected(null)} title="DLQ details" size="lg" centered>
        {selected && (
          <Stack>
            <Text><strong>Email ID:</strong> {selected.emailMessageId}</Text>
            <Text><strong>Status:</strong> {selected.status}</Text>
            <Text><strong>Event:</strong> {selected.eventType}</Text>
            <Text><strong>Failure:</strong> {selected.failureReason}</Text>
            <Text><strong>Replay count:</strong> {selected.replayCount}</Text>
            <Text><strong>Last replay:</strong> {selected.lastReplayedAt ?? '—'}</Text>
            <Text><strong>Replay outcome:</strong> {selected.replayOutcome ?? '—'}</Text>
          </Stack>
        )}
      </Modal>
    </Stack>
  )
}
