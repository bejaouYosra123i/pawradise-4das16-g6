import { describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import { DecisionBadge, HandoverResultCard, ScoreGauge } from './InterserviceUI';

describe('inter-service result UI', () => {
  it('renders a bounded score gauge and decision tone', () => {
    render(<><ScoreGauge score={0.74} /><DecisionBadge decision="MANUAL_REVIEW" /></>);
    expect(screen.getByRole('meter')).toHaveAttribute('aria-valuenow', '0.74');
    expect(screen.getByText('MANUAL REVIEW')).toHaveClass('status-warn');
  });
  it('renders a 409 handover body as blockers and conditions', () => {
    render(<HandoverResultCard result={{ reportId: 42, decision: 'BLOCKED', blockers: ['Mission active'], conditions: ['Check vaccine'] }} />);
    expect(screen.getByText('BLOCKED')).toHaveClass('status-danger');
    expect(screen.getByText('Mission active')).toBeInTheDocument();
    expect(screen.getByText('Check vaccine')).toBeInTheDocument();
  });
});
