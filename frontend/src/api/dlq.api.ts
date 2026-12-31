import { apiClient } from './client'
import type { DeadLetter } from '../types/dlq'

export async function getDeadLetters(): Promise<DeadLetter[]> {
  const response = await apiClient.get<DeadLetter[]>('/api/dlq')
  return response.data
}

export async function getDeadLetter(id: number): Promise<DeadLetter> {
  const response = await apiClient.get<DeadLetter>(`/api/dlq/${id}`)
  return response.data
}

export async function replayDeadLetter(id: number): Promise<DeadLetter> {
  const response = await apiClient.post<DeadLetter>(`/api/dlq/${id}/replay`)
  return response.data
}
