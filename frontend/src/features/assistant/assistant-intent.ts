
export type AssistantIntent =
    | 'DELIVERY_ANALYTICS'
    | 'EMAIL_HISTORY_SEARCH'
    | 'EMAIL_COMPOSITION'
    | 'GENERAL_HELP'

export function detectAssistantIntent(text: string): AssistantIntent {
    const normalized = text.toLowerCase()

    if (
        /\b(delivery analytics|analytics summary|delivery statistics|email statistics|success rate)\b/.test(normalized)
        || (
            /\b(total|how many)\b/.test(normalized)
            && /\b(emails?|sent|queued|processing|failed|cancelled)\b/.test(normalized)
            && /\b(analytics|statistics|delivery|today|last (?:7|seven) days)\b/.test(normalized)
        )
    ) {
        return 'DELIVERY_ANALYTICS'
    }

    if (
        /\b(show|find|search|list|get|display)\b/.test(normalized)
        && /\b(failed|queued|processing|sent|cancelled)\b/.test(normalized)
        && /\b(emails?|history|records?|messages?)\b/.test(normalized)
    ) {
        return 'EMAIL_HISTORY_SEARCH'
    }

    if (
        /\b(find|show|search|list|get|display)\b/.test(normalized)
        && /\b(emails?|history|recipient|subject|status)\b/.test(normalized)
    ) {
        return 'EMAIL_HISTORY_SEARCH'
    }

    if (/\b(send|compose|draft)\b/.test(normalized)) {
        return 'EMAIL_COMPOSITION'
    }

    return 'GENERAL_HELP'
}
