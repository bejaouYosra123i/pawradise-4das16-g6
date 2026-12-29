import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter } from 'react-router-dom';
import type { Report } from '../../api/lostFound';
import ReportCard from './ReportCard';
import { Dropdown, TogglePill } from './FilterBar';

afterEach(cleanup);
const report: Report = {
  id: 1, reportType: 'FOUND', reporterId: null, animalType: 'Cat', breed: null, color: null,
  size: null, distinctiveMarks: null, description: null, photoUrl: null, city: 'Tunis',
  latitude: null, longitude: null, status: 'OPEN', openedAt: null, closedAt: null,
  adoptionListingId: null, animalId: null, closureReason: null, closureNote: null, inAdoption: false,
  injured: true, medicalPriority: true,
};
describe('Compact report card', () => {
  it('omits missing fields and shows just one urgency chip', () => {
    const edit = vi.fn(), del = vi.fn();
    render(<MemoryRouter><ReportCard report={report} onOpen={vi.fn()} onEdit={edit} onDelete={del}/></MemoryRouter>);
    expect(screen.getByText('Unnamed')).toBeInTheDocument();
    expect(screen.getByText('Injured')).toBeInTheDocument();
    expect(screen.queryByText('Priority')).not.toBeInTheDocument();
    expect(screen.queryByText(/no description/i)).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /more/i }));
    fireEvent.click(within(screen.getByRole('menu')).getByRole('menuitem', { name: /delete/i }));
    expect(del).toHaveBeenCalledOnce();
  });
});
describe('Filter controls', () => {
  it('toggles a selected pill', () => {
    const click = vi.fn();
    render(<TogglePill selected onClick={click}>Dog</TogglePill>);
    const pill = screen.getByRole('button', { name: 'Dog' });
    fireEvent.click(pill);
    expect(pill).toHaveAttribute('aria-pressed', 'true');
    expect(click).toHaveBeenCalledOnce();
  });
  it('navigates and selects a dropdown option with the keyboard', () => {
    const change = vi.fn();
    render(<Dropdown label="Sort" value="newest" options={[{ value: 'newest', label: 'Newest' }, { value: 'oldest', label: 'Oldest' }]} onChange={change}/>);
    const trigger = screen.getByRole('button', { name: /Sort: Newest/ });
    fireEvent.keyDown(trigger, { key: 'ArrowDown' });
    const newest = screen.getByRole('option', { name: /Newest/ });
    expect(newest).toHaveFocus();
    fireEvent.keyDown(newest, { key: 'ArrowDown' });
    const oldest = screen.getByRole('option', { name: /Oldest/ });
    expect(oldest).toHaveFocus();
    fireEvent.keyDown(oldest, { key: 'Enter' });
    expect(change).toHaveBeenCalledWith('oldest');
    expect(trigger).toHaveFocus();
    fireEvent.click(trigger);
    fireEvent.keyDown(screen.getByRole('option', { name: /Newest/ }), { key: 'Escape' });
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument();
  });
});
