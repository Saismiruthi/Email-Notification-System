import { Box, Container, Paper, Text, Title } from '@mantine/core'
import type { ReactNode } from 'react'

interface AuthPageShellProps {
  title: string
  subtitle: string
  children: ReactNode
}

export function AuthPageShell({ title, subtitle, children }: AuthPageShellProps) {
  return (
    <Box
      mih="100vh"
      style={{
        background: 'linear-gradient(145deg, #07132F 0%, #10275A 55%, #087F7A 100%)',
        display: 'grid',
        placeItems: 'center',
        padding: 'clamp(12px, 4vw, 24px)',
      }}
    >
      <Container size={430} w="100%">
        <Text c="#71DDD8" fw={700} size="sm" mb="xs" ta="center">
          GROWFIN EMAIL NOTIFICATION
        </Text>
        <Paper p={{ base: 'md', sm: 32 }} radius="lg" shadow="xl">
          <Title order={2} ta="center" mb={6}>
            {title}
          </Title>
          <Text c="dimmed" ta="center" mb="xl">
            {subtitle}
          </Text>
          {children}
        </Paper>
      </Container>
    </Box>
  )
}
