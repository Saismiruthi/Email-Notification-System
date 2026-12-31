import { describe, expect, it } from 'vitest'
import {
  createSampleVariables,
  detectPlaceholders,
  getTemplatePlaceholders,
} from './template-utils'

describe('template placeholders', () => {
  it('detects and deduplicates placeholders', () => {
    expect(detectPlaceholders('Hello {{customerName}}, order {{orderId}}')).toEqual([
      'customerName',
      'orderId',
    ])
    expect(getTemplatePlaceholders('{{orderId}}', '<p>{{customerName}} {{orderId}}</p>')).toEqual([
      'orderId',
      'customerName',
    ])
  })

  it('creates editable sample variables', () => {
    expect(createSampleVariables(['customerName', 'amount'])).toEqual({
      customerName: 'Sample customerName',
      amount: 'Sample amount',
    })
  })
})
