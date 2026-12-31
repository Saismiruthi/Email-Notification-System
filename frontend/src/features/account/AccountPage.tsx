import { Avatar, Badge, Card, Stack, Text, Title } from '@mantine/core'
import { useAuth } from '../../auth/useAuth'

interface AccountPageProps {
  mode: 'profile' | 'account'
}

export function AccountPage({ mode }: AccountPageProps) {
  const { user } = useAuth()

  return (
    <Stack gap="lg">
      <div>
        <Title order={2}>{mode === 'profile' ? 'Profile' : 'Account Details'}</Title>
        <Text c="dimmed">
          {mode === 'profile'
            ? 'View your authenticated profile information.'
            : 'Read-only account information for this session.'}
        </Text>
      </div>
      <Card withBorder p={{ base: 'md', sm: 'xl' }} maw={520} w="100%">
        <Stack>
          <Avatar color="teal" size="lg" radius="xl">
            {user?.email.slice(0, 2).toUpperCase()}
          </Avatar>
          <div>
            <Text size="xs" c="dimmed" fw={600}>EMAIL ADDRESS</Text>
            <Text fw={600} style={{ overflowWrap: 'anywhere' }}>{user?.email}</Text>
          </div>
          <div>
            <Text size="xs" c="dimmed" fw={600}>ROLE</Text>
            <Badge>{user?.role}</Badge>
          </div>
          <Text size="xs" c="dimmed">
            Profile editing is not currently supported by the backend.
          </Text>
        </Stack>
      </Card>
    </Stack>
  )
}
