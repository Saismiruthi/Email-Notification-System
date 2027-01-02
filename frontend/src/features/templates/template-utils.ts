
export function detectPlaceholders(value: string): string[] {
    const placeholders = new Set<string>()
    let index = 0

    while (index < value.length - 1) {
        if (value[index] !== '{' || value[index + 1] !== '{') {
            index++
            continue
        }

        const contentStart = index + 2
        let cursor = contentStart
        let nestedOpening = -1
        let closingFound = false

        while (cursor < value.length - 1) {
            if (value[cursor] === '{' && value[cursor + 1] === '{') {
                nestedOpening = cursor
                break
            }

            if (value[cursor] === '}' && value[cursor + 1] === '}') {
                const content = value.slice(contentStart, cursor)
                const placeholder = content.trim()

                if (
                    !content.includes('{') &&
                    !content.includes('}') &&
                    placeholder.length > 0
                ) {
                    placeholders.add(placeholder)
                }

                index = cursor + 2
                closingFound = true
                break
            }

            cursor++
        }

        if (nestedOpening !== -1) {
            index = nestedOpening
            continue
        }

        if (!closingFound) {
            break
        }
    }

    return Array.from(placeholders)
}

export function getTemplatePlaceholders(
    subject: string,
    htmlBody: string,
): string[] {
    return Array.from(
        new Set([
            ...detectPlaceholders(subject),
            ...detectPlaceholders(htmlBody),
        ]),
    )
}

export function createSampleVariables(
    placeholders: string[],
): Record<string, string> {
    return Object.fromEntries(
        placeholders.map((placeholder) => [
            placeholder,
            `Sample ${placeholder}`,
        ]),
    )
}
