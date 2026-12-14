import { selectDefaultCompetition, SeasonChoice } from './select-default-competition';

function row(id: number, slug: string, current: boolean): SeasonChoice {
  return { id, slug, current };
}

describe('selectDefaultCompetition', () => {
  const olderPremier = row(1, 'premier-league', false);
  const currentPremier = row(8, 'premier-league', true);
  const currentMls = row(9, 'mls', true);
  const olderMls = row(3, 'mls', false);

  it('opens the competition named in the query even when it is a past season', () => {
    const chosen = selectDefaultCompetition(
      [olderPremier, currentPremier, currentMls],
      olderPremier.id,
    );
    expect(chosen?.id).toBe(olderPremier.id);
  });

  it('defaults to the current Premier League row', () => {
    const chosen = selectDefaultCompetition(
      [olderPremier, olderMls, currentMls, currentPremier],
      null,
    );
    expect(chosen?.id).toBe(currentPremier.id);
  });

  it('falls through when the query id is not in the list', () => {
    const chosen = selectDefaultCompetition([olderPremier, currentPremier], 404);
    expect(chosen?.id).toBe(currentPremier.id);
  });

  it('uses another current league when Premier League is absent', () => {
    const chosen = selectDefaultCompetition([olderMls, currentMls], null);
    expect(chosen?.id).toBe(currentMls.id);
  });

  it('uses the first row when nothing is marked current', () => {
    const chosen = selectDefaultCompetition([olderPremier, olderMls], null);
    expect(chosen?.id).toBe(olderPremier.id);
  });

  it('returns null for an empty list', () => {
    expect(selectDefaultCompetition([], 1)).toBeNull();
  });
});
