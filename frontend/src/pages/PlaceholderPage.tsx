import { Paper, Stack, Text, Title } from '@mantine/core'

interface PlaceholderPageProps {
  title: string
  description: string
}

export function PlaceholderPage({ title, description }: PlaceholderPageProps) {
  return (
    <Stack>
      <Title order={2}>{title}</Title>
      <Text c="dimmed">{description}</Text>
      <Paper withBorder p="xl" bg="white">
        <Text c="dimmed">This screen is intentionally not implemented in Phase 2.</Text>
      </Paper>
    </Stack>
  )
}
