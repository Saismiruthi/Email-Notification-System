const placeholderPattern = /{{\s*([^{}]+?)\s*}}/g

export function detectPlaceholders(value: string): string[] {
  const placeholders = new Set<string>()
  for (const match of value.matchAll(placeholderPattern)) {
    placeholders.add(match[1].trim())
  }
  return Array.from(placeholders)
}

export function getTemplatePlaceholders(subject: string, htmlBody: string): string[] {
  return Array.from(new Set([...detectPlaceholders(subject), ...detectPlaceholders(htmlBody)]))
}

export function createSampleVariables(placeholders: string[]): Record<string, string> {
  return Object.fromEntries(placeholders.map((placeholder) => [placeholder, `Sample ${placeholder}`]))
}
