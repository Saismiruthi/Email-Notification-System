
import {
    Alert,
    Button,
    Group,
    Paper,
    ScrollArea,
    Stack,
    Text,
    TextInput,
    Textarea,
    Title,
} from '@mantine/core'
import { Mic, MicOff, Send, Square, Volume2 } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { getEmailHistory, sendEmail } from '../../api/emails.api'
import { getTemplates, previewTemplate } from '../../api/templates.api'
import { getTemplatePlaceholders } from '../templates/template-utils'
import type { Template } from '../../types/templates'
import {
    getAnalyticsSummary,
    getDailyActivity,
    getDateRange,
} from '../../api/analytics.api'
import { detectAssistantIntent } from './assistant-intent'

interface Message {
    role: 'user' | 'assistant'
    text: string
    id?: number
}

interface CompositionDraft {
    recipient: string
    template: Template
    variables: Record<string, unknown>
    preview: { subject: string; htmlBody: string }
}

let nextMessageId = 1

interface SpeechRecognitionEventLike {
    results: ArrayLike<{ 0: { transcript: string } }>
}

interface SpeechRecognitionLike {
    lang: string
    continuous: boolean
    interimResults: boolean
    onresult: ((event: SpeechRecognitionEventLike) => void) | null
    onerror: ((event: { error: string }) => void) | null
    onend: (() => void) | null
    start(): void
    stop(): void
}

type SpeechRecognitionConstructor = new () => SpeechRecognitionLike

declare global {
    interface Window {
        SpeechRecognition?: SpeechRecognitionConstructor
        webkitSpeechRecognition?: SpeechRecognitionConstructor
    }
}


function isAsciiLetterOrDigit(char: string | undefined): boolean {
    if (!char) return false

    const code = char.charCodeAt(0)

    return (
        (code >= 48 && code <= 57) ||
        (code >= 65 && code <= 90) ||
        (code >= 97 && code <= 122)
    )
}

function isAsciiLetter(char: string | undefined): boolean {
    if (!char) return false

    const code = char.charCodeAt(0)

    return (
        (code >= 65 && code <= 90) ||
        (code >= 97 && code <= 122)
    )
}

function isLocalPartCharacter(char: string): boolean {
    return isAsciiLetterOrDigit(char) || '._%+-'.includes(char)
}

function isDomainCharacter(char: string): boolean {
    return isAsciiLetterOrDigit(char) || '.-'.includes(char)
}

function extractEmail(text: string): string | undefined {
    let searchFrom = 0

    while (searchFrom < text.length) {
        const atIndex = text.indexOf('@', searchFrom)

        if (atIndex === -1) return undefined

        let localStart = atIndex - 1

        while (
            localStart >= 0 &&
            isLocalPartCharacter(text[localStart])
            ) {
            localStart--
        }

        let domainEnd = atIndex + 1

        while (
            domainEnd < text.length &&
            isDomainCharacter(text[domainEnd])
            ) {
            domainEnd++
        }

        // Ignore punctuation following an email address.
        while (
            domainEnd > atIndex + 1 &&
            (text[domainEnd - 1] === '.' || text[domainEnd - 1] === '-')
            ) {
            domainEnd--
        }

        const localPart = text.slice(localStart + 1, atIndex)
        const domain = text.slice(atIndex + 1, domainEnd)

        const labels = domain.split('.')
        const topLevelDomain = labels[labels.length - 1] ?? ''

        const validLocalPart =
            localPart.length > 0 &&
            localPart.length <= 64 &&
            !localPart.startsWith('.') &&
            !localPart.endsWith('.') &&
            !localPart.includes('..')

        const validDomain =
            domain.length <= 253 &&
            labels.length >= 2 &&
            labels.every((label) =>
                label.length > 0 &&
                isAsciiLetterOrDigit(label[0]) &&
                isAsciiLetterOrDigit(label[label.length - 1]) &&
                [...label].every(
                    (char) => isAsciiLetterOrDigit(char) || char === '-',
                ),
            ) &&
            topLevelDomain.length >= 2 &&
            [...topLevelDomain].every(isAsciiLetter)

        if (validLocalPart && validDomain) {
            return text.slice(localStart + 1, domainEnd)
        }

        searchFrom = atIndex + 1
    }

    return undefined
}


function extractVariableValue(text: string, labels: string[]): string | undefined {
    for (const label of labels) {
        const pattern = new RegExp(`${label}\\s*(?:is|:|-)?\\s*([^,.]+)`, 'i')
        const match = text.match(pattern)
        if (match?.[1]) return match[1].trim()
    }
    return undefined
}


function isAsciiDigit(char: string | undefined): boolean {
    return char !== undefined && char >= '0' && char <= '9'
}

function isAsciiWordCharacter(char: string | undefined): boolean {
    return (
        isAsciiLetterOrDigit(char) ||
        char === '_'
    )
}

function skipWhitespace(text: string, start: number): number {
    let index = start

    while (index < text.length && text[index].trim() === '') {
        index++
    }

    return index
}

function readAmountNumber(
    text: string,
    start: number,
): string | undefined {
    const numberStart = skipWhitespace(text, start)
    let index = numberStart
    let hasDigit = false

    while (
        index < text.length &&
        (isAsciiDigit(text[index]) || text[index] === ',')
        ) {
        if (isAsciiDigit(text[index])) {
            hasDigit = true
        }

        index++
    }

    if (
        text[index] === '.' &&
        isAsciiDigit(text[index + 1])
    ) {
        index++

        while (isAsciiDigit(text[index])) {
            hasDigit = true
            index++
        }
    }

    return hasDigit
        ? text.slice(numberStart, index)
        : undefined
}

function parseAmountAfterLabel(
    text: string,
    start: number,
): string | undefined {
    const lowerText = text.toLowerCase()
    let index = skipWhitespace(text, start)

    if (
        lowerText.startsWith('is', index) &&
        !isAsciiWordCharacter(lowerText[index + 2])
    ) {
        index += 2
    } else if (text[index] === ':' || text[index] === '-') {
        index++
    }

    index = skipWhitespace(text, index)

    if (text[index] === '₹') {
        index++
    } else if (lowerText.startsWith('rs', index)) {
        index += 2

        if (text[index] === '.') {
            index++
        }
    } else if (lowerText.startsWith('inr', index)) {
        index += 3
    }

    return readAmountNumber(text, index)
}

function extractAmount(text: string): string | undefined {
    const lowerText = text.toLowerCase()
    let amountIndex = 0

    while (amountIndex < text.length) {
        amountIndex = lowerText.indexOf('amount', amountIndex)

        if (amountIndex === -1) break

        const before = lowerText[amountIndex - 1]
        const after = lowerText[amountIndex + 6]

        const wholeWord =
            !isAsciiWordCharacter(before) &&
            !isAsciiWordCharacter(after)

        if (wholeWord) {
            const amount = parseAmountAfterLabel(
                text,
                amountIndex + 6,
            )

            if (amount) return `₹${amount}`
        }

        amountIndex += 6
    }

    // Also support a rupee amount without the word "amount".
    let rupeeIndex = 0

    while (rupeeIndex < text.length) {
        rupeeIndex = text.indexOf('₹', rupeeIndex)

        if (rupeeIndex === -1) break

        const amount = readAmountNumber(text, rupeeIndex + 1)

        if (amount) return `₹${amount}`

        rupeeIndex++
    }

    return undefined
}


function selectTemplate(templates: Template[]): Template | undefined {
    const preferred = templates.find((template) =>
        `${template.name} ${template.subject}`.toLowerCase().includes('order'),
    )
    return preferred ?? templates[0]
}

function fillVariables(
    placeholders: string[],
    text: string,
): Record<string, unknown> {
    const customerName = extractVariableValue(text, [
        'customer',
        'customer name',
        'for',
    ])
    const orderId = extractVariableValue(text, ['order id', 'order'])
    const amount = extractAmount(text)

    return Object.fromEntries(
        placeholders.map((placeholder) => {
            const key = placeholder.toLowerCase()

            if (key.includes('customer') || key.includes('name')) {
                return [placeholder, customerName ?? '']
            }

            if (key.includes('order')) {
                return [placeholder, orderId ?? '']
            }

            if (key.includes('amount') || key.includes('total')) {
                return [placeholder, amount ?? '']
            }

            return [placeholder, '']
        }),
    )
}

export function MailAssistantPage() {
    const [messages, setMessages] = useState<Message[]>([
        {
            role: 'assistant',
            text: 'I can help search email history, summarize delivery analytics, or prepare an email. I never send until you confirm.',
        },
    ])

    const [input, setInput] = useState('')
    const [listening, setListening] = useState(false)
    const [busy, setBusy] = useState(false)
    const [speechError, setSpeechError] = useState('')
    const [compositionDraft, setCompositionDraft] =
        useState<CompositionDraft | null>(null)
    const [speakingMessageId, setSpeakingMessageId] =
        useState<number | null>(null)

    // Derive browser speech support instead of updating state inside an effect.
    const speechSynthesisSupported =
        typeof window !== 'undefined' && 'speechSynthesis' in window

    const recognitionRef = useRef<SpeechRecognitionLike | null>(null)

    // Clean up voice recognition and speech when the component unmounts.
    useEffect(() => {
        return () => {
            recognitionRef.current?.stop()

            if ('speechSynthesis' in window) {
                window.speechSynthesis.cancel()
            }
        }
    }, [])

    const addMessage = (role: Message['role'], text: string) => {
        setMessages((current) => [
            ...current,
            { role, text, id: nextMessageId++ },
        ])
    }

    const stopSpeaking = () => {
        if ('speechSynthesis' in window) {
            window.speechSynthesis.cancel()
        }
        setSpeakingMessageId(null)
    }

    const speakMessage = (messageId: number, text: string) => {
        if (!('speechSynthesis' in window)) {
            setSpeechError('Text-to-speech is not supported in this browser.')
            return
        }

        window.speechSynthesis.cancel()

        const utterance = new SpeechSynthesisUtterance(text)

        utterance.onend = () => setSpeakingMessageId(null)
        utterance.onerror = () => setSpeakingMessageId(null)

        setSpeakingMessageId(messageId)
        window.speechSynthesis.speak(utterance)
    }

    const processText = async (text: string) => {
        const normalized = text.toLowerCase().trim()
        const intent = detectAssistantIntent(normalized)

        addMessage('user', text)
        setBusy(true)

        try {
            if (intent === 'DELIVERY_ANALYTICS') {
                const range = getDateRange(7)

                const [summary, daily] = await Promise.all([
                    getAnalyticsSummary(range.fromDate, range.toDate),
                    getDailyActivity(range.fromDate, range.toDate),
                ])

                const metric = (value: number | undefined) =>
                    typeof value === 'number' && Number.isFinite(value)
                        ? value
                        : null

                const total = metric(summary.totalEmails)
                const sent = metric(summary.sent)
                const queued = metric(summary.queued)
                const processing = metric(summary.processing)
                const failed = metric(summary.failed)
                const cancelled = metric(summary.cancelled)
                const successRate = metric(summary.successRate)

                const formatMetric = (value: number | null) =>
                    value === null ? 'unavailable' : value

                const response = [
                    'Delivery analytics for the last 7 days:',
                    `Total emails: ${formatMetric(total)}`,
                    `Sent emails: ${formatMetric(sent)}`,
                    `Queued emails: ${formatMetric(queued)}`,
                    `Processing emails: ${formatMetric(processing)}`,
                    `Failed emails: ${formatMetric(failed)}`,
                    `Cancelled emails: ${formatMetric(cancelled)}`,
                    `Success rate: ${successRate === null ? 'unavailable' : `${successRate}%`}`,
                    daily.length === 0
                        ? 'No daily activity rows were returned.'
                        : `Daily activity: ${daily.length} day${daily.length === 1 ? '' : 's'} returned.`,
                ].join('\n')

                addMessage('assistant', response)
            } else if (
                intent === 'EMAIL_HISTORY_SEARCH' &&
                /failed|failure/i.test(normalized)
            ) {
                const result = await getEmailHistory({
                    status: 'FAILED',
                    page: 0,
                    size: 10,
                })

                const response = result.content.length
                    ? `I found ${result.page.totalElements} failed email${result.page.totalElements === 1 ? '' : 's'} in the history. The latest is email #${result.content[0].id}.`
                    : 'There are no failed emails matching the current history.'

                addMessage('assistant', response)
            } else if (
                intent === 'EMAIL_HISTORY_SEARCH' &&
                /sent to|emails to|find emails/i.test(normalized)
            ) {
                const recipient = extractEmail(normalized)

                if (!recipient) {
                    addMessage(
                        'assistant',
                        'Which recipient email address should I search?',
                    )
                } else {
                    const result = await getEmailHistory({
                        recipient,
                        page: 0,
                        size: 10,
                    })

                    const response = result.content.length
                        ? `I found ${result.page.totalElements} email${result.page.totalElements === 1 ? '' : 's'} for ${recipient}. The latest subject is "${result.content[0].subject}".`
                        : `No email history was found for ${recipient}.`

                    addMessage('assistant', response)
                }
            } else if (intent === 'EMAIL_HISTORY_SEARCH') {
                const recipient = extractEmail(normalized)

                const result = await getEmailHistory({
                    recipient,
                    page: 0,
                    size: 10,
                })

                const response = result.content.length
                    ? `I found ${result.page.totalElements} email${result.page.totalElements === 1 ? '' : 's'} in the history. The latest is email #${result.content[0].id}.`
                    : 'No email history was found for this request.'

                addMessage('assistant', response)
            } else if (intent === 'EMAIL_COMPOSITION') {
                const recipient = extractEmail(text)

                if (!recipient) {
                    addMessage(
                        'assistant',
                        'Which recipient email address should I use?',
                    )
                } else {
                    const templates = await getTemplates()
                    const template = selectTemplate(templates)

                    if (!template) {
                        addMessage(
                            'assistant',
                            'No email templates are available. Create a template before composing email in the assistant.',
                        )
                    } else {
                        const placeholders = getTemplatePlaceholders(
                            template.subject,
                            template.htmlBody,
                        )

                        const variables = fillVariables(placeholders, text)

                        const preview = await previewTemplate(template.id, {
                            variables,
                        })

                        setCompositionDraft({
                            recipient,
                            template,
                            variables,
                            preview,
                        })

                        const missing = placeholders.filter(
                            (name) => !variables[name],
                        )

                        addMessage(
                            'assistant',
                            [
                                `Draft prepared using template "${template.name}".`,
                                `Recipient: ${recipient}`,
                                `Subject: ${preview.subject}`,
                                missing.length
                                    ? `Missing or incorrect values: ${missing.join(', ')}. Reply with corrected values before sending.`
                                    : 'Review the rendered preview below, then confirm to send.',
                            ].join('\n'),
                        )
                    }
                }
            } else {
                addMessage(
                    'assistant',
                    'I can search email history, summarize delivery analytics, or guide you through composing an email. What would you like to do?',
                )
            }
        } catch {
            addMessage(
                'assistant',
                'I could not complete that request because the backend is unavailable or permission was denied.',
            )
        } finally {
            setBusy(false)
        }
    }

    const toggleVoice = () => {
        setSpeechError('')

        const Recognition =
            window.SpeechRecognition ?? window.webkitSpeechRecognition

        if (!Recognition) {
            setSpeechError(
                'Voice recognition is not supported in this browser. Text input remains available.',
            )
            return
        }

        if (listening) {
            recognitionRef.current?.stop()
            setListening(false)
            return
        }

        const recognition = new Recognition()

        recognition.lang = 'en-US'
        recognition.continuous = false
        recognition.interimResults = false

        recognition.onresult = (event) => {
            const transcript = event.results[0]?.[0]?.transcript ?? ''
            setInput(transcript)
        }

        recognition.onerror = (event) => {
            setListening(false)
            setSpeechError(`Voice input error: ${event.error}`)
        }

        recognition.onend = () => setListening(false)

        recognitionRef.current = recognition
        recognition.start()
        setListening(true)
    }

    const submit = () => {
        if (!input.trim() || busy) return

        const text = input.trim()
        setInput('')
        void processText(text)
    }

    return (
        <Stack gap="lg">
            <div>
                <Title order={2}>Mail Assistant</Title>
                <Text c="dimmed">
                    Intent-based text and voice assistant for email operations.
                </Text>
            </div>

            {speechError && <Alert color="yellow">{speechError}</Alert>}

            <Paper withBorder p="md" style={{ minHeight: 480 }}>
                <ScrollArea h={420}>
                    <Stack>
                        {messages.map((message, index) => (
                            <Paper
                                key={message.id ?? `${message.role}-${index}`}
                                p="md"
                                bg={message.role === 'assistant' ? '#F5F7FA' : '#E7F8F7'}
                                style={{
                                    alignSelf:
                                        message.role === 'assistant' ? 'flex-start' : 'flex-end',
                                    maxWidth: '92%',
                                }}
                            >
                                <Text size="xs" fw={700} c="dimmed">
                                    {message.role === 'assistant' ? 'Assistant' : 'You'}
                                </Text>

                                <Text>{message.text}</Text>

                                {message.role === 'assistant' && (
                                    <Group gap="xs" mt="xs">
                                        <Button
                                            variant="subtle"
                                            size="compact-xs"
                                            leftSection={<Volume2 size={14} />}
                                            onClick={() =>
                                                speakMessage(message.id ?? index, message.text)
                                            }
                                            disabled={!speechSynthesisSupported}
                                            aria-label="Read this message aloud"
                                        >
                                            Read aloud
                                        </Button>

                                        {speakingMessageId === (message.id ?? index) && (
                                            <Button
                                                variant="subtle"
                                                color="red"
                                                size="compact-xs"
                                                leftSection={<Square size={14} />}
                                                onClick={stopSpeaking}
                                            >
                                                Stop
                                            </Button>
                                        )}
                                    </Group>
                                )}
                            </Paper>
                        ))}
                    </Stack>
                </ScrollArea>
            </Paper>

            {compositionDraft && (
                <Paper withBorder p="lg">
                    <Stack>
                        <Title order={4}>Email draft</Title>

                        <Text>
                            <strong>Recipient:</strong> {compositionDraft.recipient}
                        </Text>

                        <Text>
                            <strong>Template:</strong> {compositionDraft.template.name}
                        </Text>

                        {Object.entries(compositionDraft.variables).map(([name, value]) => (
                            <TextInput
                                key={name}
                                label={name}
                                value={String(value ?? '')}
                                onChange={(event) => {
                                    const nextValue = event.currentTarget.value

                                    setCompositionDraft((current) =>
                                        current
                                            ? {
                                                ...current,
                                                variables: {
                                                    ...current.variables,
                                                    [name]: nextValue,
                                                },
                                            }
                                            : current,
                                    )
                                }}
                            />
                        ))}

                        <Button
                            variant="light"
                            onClick={async () => {
                                const preview = await previewTemplate(
                                    compositionDraft.template.id,
                                    {
                                        variables: compositionDraft.variables,
                                    },
                                )

                                setCompositionDraft((current) =>
                                    current ? { ...current, preview } : current,
                                )
                            }}
                        >
                            Update preview
                        </Button>

                        <Text fw={600}>{compositionDraft.preview.subject}</Text>

                        <iframe
                            title="Assistant email preview"
                            sandbox=""
                            srcDoc={compositionDraft.preview.htmlBody}
                            style={{
                                width: '100%',
                                minHeight: 360,
                                border: '1px solid #EAECF0',
                                borderRadius: 8,
                            }}
                        />

                        <Group wrap="wrap">
                            <Button
                                loading={busy}
                                onClick={async () => {
                                    setBusy(true)

                                    try {
                                        const result = await sendEmail({
                                            recipient: compositionDraft.recipient,
                                            templateId: compositionDraft.template.id,
                                            variables: compositionDraft.variables,
                                        })

                                        addMessage(
                                            'assistant',
                                            `Email #${result.id} was accepted with status ${result.status}. Final delivery status is not confirmed by the send request.`,
                                        )

                                        setCompositionDraft(null)
                                    } catch {
                                        addMessage(
                                            'assistant',
                                            'The email could not be sent. Review the draft and try again.',
                                        )
                                    } finally {
                                        setBusy(false)
                                    }
                                }}
                            >
                                Confirm and send
                            </Button>

                            <Button
                                variant="default"
                                onClick={() => {
                                    setCompositionDraft(null)
                                    addMessage(
                                        'assistant',
                                        'Email draft cancelled. No email was sent.',
                                    )
                                }}
                            >
                                Cancel
                            </Button>
                        </Group>
                    </Stack>
                </Paper>
            )}

            <Paper withBorder p="md">
                <Textarea
                    label="Message"
                    value={input}
                    onChange={(event) => setInput(event.currentTarget.value)}
                    placeholder="Try: How many emails failed? or Find emails sent to customer@example.com"
                    minRows={2}
                    onKeyDown={(event) => {
                        if (event.key === 'Enter' && !event.shiftKey) {
                            event.preventDefault()
                            submit()
                        }
                    }}
                />

                <Group justify="space-between" mt="md" wrap="wrap">
                    <Group wrap="wrap">
                        <Button
                            variant={listening ? 'filled' : 'light'}
                            color={listening ? 'red' : 'teal'}
                            leftSection={
                                listening ? <MicOff size={16} /> : <Mic size={16} />
                            }
                            onClick={toggleVoice}
                        >
                            {listening ? 'Stop listening' : 'Voice input'}
                        </Button>
                    </Group>

                    <Button
                        leftSection={<Send size={16} />}
                        loading={busy}
                        onClick={submit}
                    >
                        Send
                    </Button>
                </Group>
            </Paper>
        </Stack>
    )
}
