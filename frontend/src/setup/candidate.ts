import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, ApiError } from '../api/client';

export const DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'] as const;
export type Day = (typeof DAYS)[number];
export type Week = Record<Day, number>;

export interface Profile {
  candidateType: 'FRESHER' | 'EXPERIENCED';
  experienceYears: number;
  targetRole: string;
  targetCompany: string | null;
  language: string;
  selfRatedLevel: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
  interviewedBefore: boolean;
  startDate: string;
  targetDate: string;
  timezone: string;
}

export interface Preferences {
  difficultyPolicy: 'GENTLE' | 'BALANCED' | 'STRETCH';
  revisionPolicy: 'LIGHT' | 'STANDARD' | 'FREQUENT';
  includeAssessments: boolean;
  dailyQuestionTarget: number;
  maxHardPerDay: number;
  breakMinutesPerHour: number;
}

export interface NewException {
  date: string;
  availableMinutes: number;
  reason: string;
}

export interface Availability {
  minutes: Week;
  exceptions: { id: string; date: string; availableMinutes: number; reason: string | null }[];
}

export type Rating = 'WEAK' | 'COMFORTABLE' | 'COMPLETED';
/** Ratings by topic ID. A topic that is not listed is new to the candidate. */
export type Ratings = Record<string, Rating>;

export interface Setup {
  goalSet: boolean;
  targetDate: string | null;
  studyDays: number;
  totalMinutes: number;
  crowdedDay: { availableMinutes: number; questions: number; assumedMinutesPerQuestion: number } | null;
}

/** The saved goal, or null before the first one is saved. */
export function useProfile() {
  return useQuery({
    queryKey: ['profile'],
    queryFn: async (): Promise<Profile | null> => {
      try {
        return await api<Profile>('GET', '/me/profile');
      } catch (error) {
        if (error instanceof ApiError && error.code === 'PROFILE_NOT_SET') return null;
        throw error;
      }
    },
  });
}

export const usePreferences = () =>
  useQuery({ queryKey: ['preferences'], queryFn: () => api<Preferences>('GET', '/me/preferences') });

export const useAvailability = () =>
  useQuery({ queryKey: ['availability'], queryFn: () => api<Availability>('GET', '/me/availability') });

export const useRatings = () =>
  useQuery({
    queryKey: ['ratings'],
    queryFn: async () => (await api<{ ratings: Ratings }>('GET', '/me/topics')).ratings,
  });

export const useSetup = () => useQuery({ queryKey: ['setup'], queryFn: () => api<Setup>('GET', '/me/setup') });

/** Runs a change, then refreshes what it affects. The setup summary depends on everything here. */
function useChange<Input>(run: (input: Input) => Promise<unknown>, key: string) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: run,
    onSuccess: () =>
      Promise.all([
        client.invalidateQueries({ queryKey: [key] }),
        client.invalidateQueries({ queryKey: ['setup'] }),
      ]),
  });
}

export const useSaveProfile = () =>
  useChange((body: Profile) => api('PUT', '/me/profile', body), 'profile');
export const useSavePreferences = () =>
  useChange((body: Preferences) => api('PUT', '/me/preferences', body), 'preferences');
export const useSaveWeek = () =>
  useChange((minutes: Week) => api('PUT', '/me/availability', { minutes }), 'availability');
export const useSaveRatings = () =>
  useChange((ratings: Ratings) => api('PUT', '/me/topics', { ratings }), 'ratings');
export const useAddException = () =>
  useChange((body: NewException) => api('POST', '/me/availability/exceptions', body), 'availability');
export const useRemoveException = () =>
  useChange((id: string) => api('DELETE', `/me/availability/exceptions/${id}`), 'availability');
