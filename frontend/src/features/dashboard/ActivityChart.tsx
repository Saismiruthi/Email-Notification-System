import { Center, Paper, Text, Title } from '@mantine/core'
import {
  CartesianGrid,
  Legend,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import type { DailyEmailActivity } from '../../types/dashboard'

const series = [
  { key: 'queued', label: 'Queued', color: '#4C78D9' },
  { key: 'processing', label: 'Processing', color: '#F59F00' },
  { key: 'sent', label: 'Sent', color: '#16A7A1' },
  { key: 'failed', label: 'Failed', color: '#D92D20' },
  { key: 'cancelled', label: 'Cancelled', color: '#98A2B3' },
] as const

export function ActivityChart({ data }: { data: DailyEmailActivity[] }) {
  const hasData = data.some((item) =>
    series.some(({ key }) => item[key] > 0),
  )

  return (
    <Paper withBorder p={{ base: 'sm', sm: 'lg' }} bg="white" style={{ minHeight: 390 }}>
      <Title order={4} mb="xs">Email activity</Title>
      <Text size="sm" c="dimmed" mb="lg">Daily delivery activity for the selected seven-day range</Text>
      {!hasData ? (
        <Center h={270}>
          <Text c="dimmed">No email activity was recorded in this period.</Text>
        </Center>
      ) : (
        <div style={{ width: '100%', height: 290, minWidth: 0 }}>
          <ResponsiveContainer>
            <LineChart data={data}>
              <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#EAECF0" />
              <XAxis dataKey="date" tick={{ fontSize: 12 }} />
              <YAxis allowDecimals={false} tick={{ fontSize: 12 }} />
              <Tooltip />
              <Legend />
              {series.map(({ key, label, color }) => (
                <Line
                  key={key}
                  type="monotone"
                  dataKey={key}
                  name={label}
                  stroke={color}
                  strokeWidth={2}
                  dot={{ r: 3 }}
                  activeDot={{ r: 5 }}
                />
              ))}
            </LineChart>
          </ResponsiveContainer>
        </div>
      )}
    </Paper>
  )
}
