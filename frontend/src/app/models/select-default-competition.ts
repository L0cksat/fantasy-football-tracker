/**
 * Dashboard default. The backend marks `current` once per league; this helper does not
 * re-parse season labels. An explicit `?competition=` id wins, including a past season.
 */
export interface SeasonChoice {
  id: number;
  slug: string;
  current: boolean;
}

export function selectDefaultCompetition<T extends SeasonChoice>(
  competitions: readonly T[],
  requestedId: number | null,
): T | null {
  if (!competitions.length) {
    return null;
  }
  if (requestedId != null && Number.isFinite(requestedId)) {
    const byQuery = competitions.find((item) => item.id === requestedId);
    if (byQuery) {
      return byQuery;
    }
  }
  return (
    competitions.find((item) => item.slug === 'premier-league' && item.current) ??
    competitions.find((item) => item.current) ??
    competitions[0]
  );
}
