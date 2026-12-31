import { Badge } from '@mantine/core'
import type { EmailStatus } from '../../types/dashboard'

const statusColors: Record<EmailStatus, string> = {
  QUEUED: 'blue',
  PROCESSING: 'yellow',
  SENT: 'teal',
  FAILED: 'red',
  CANCELLED: 'gray',
}

export function StatusBadge({ status }: { status: EmailStatus }) {
  return (
    <Badge color={statusColors[status]} variant="light" radius="sm">
      {status}
    </Badge>
  )
}
