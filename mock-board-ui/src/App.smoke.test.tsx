import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import App from './App'

describe('App smoke', () => {
  it('renders the mock-board shell heading', () => {
    render(<App />)
    expect(screen.getByRole('heading', { name: 'mock-board' })).toBeInTheDocument()
  })
})
