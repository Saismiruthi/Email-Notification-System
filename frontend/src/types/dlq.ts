export interface DeadLetter {
  id: number
  emailMessageId: number
  eventType: string
  status: string
  failureReason: string
  replayCount: number
  createdAt: string
  lastReplayedAt: string | null
  replayRequestedBy: string | null
  replayRequestedAt: string | null
  replayOutcome: string | null
  replayOutboxEventId: number | null
}
