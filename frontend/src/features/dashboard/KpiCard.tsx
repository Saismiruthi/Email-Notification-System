import { Paper, Text, ThemeIcon } from '@mantine/core'
import type { ComponentType } from 'react'

interface KpiCardProps {
  label: string
  value: number
  icon: ComponentType<{ size?: number; color?: string }>
  color: string
  hint?: string
  suffix?: string
}

export function KpiCard({ label, value, icon: Icon, color, hint, suffix = '' }: KpiCardProps) {
  return (
    <Paper withBorder p="lg" bg="white" style={{ boxShadow: '0 1px 3px rgba(16,24,40,.06)' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
        <div>
          <Text size="sm" c="dimmed" fw={500}>
            {label}
          </Text>
          <Text size="28px" fw={700} mt={6} lh={1}>
            {value.toLocaleString()}{suffix}
          </Text>
          {hint && (
            <Text size="xs" c="dimmed" mt="xs">
              {hint}
            </Text>
          )}
        </div>
        <ThemeIcon variant="light" color={color} radius="md" size={42}>
          <Icon size={20} />
        </ThemeIcon>
      </div>
    </Paper>
  )
}
