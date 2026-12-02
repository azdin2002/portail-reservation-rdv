const DAYS_SHORT = ['Dim', 'Lun', 'Mar', 'Mer', 'Jeu', 'Ven', 'Sam'];
const DAYS_LONG = [
  'Dimanche',
  'Lundi',
  'Mardi',
  'Mercredi',
  'Jeudi',
  'Vendredi',
  'Samedi',
];
const MONTHS_LONG = [
  'Janvier',
  'Février',
  'Mars',
  'Avril',
  'Mai',
  'Juin',
  'Juillet',
  'Août',
  'Septembre',
  'Octobre',
  'Novembre',
  'Décembre',
];

const DEFAULT_TIMEZONE = 'Africa/Casablanca';

export function isValidIsoDate(isoDate: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(isoDate)) {
    return false;
  }
  const [y, m, d] = isoDate.split('-').map(Number);
  const candidate = new Date(y, m - 1, d);
  return (
    candidate.getFullYear() === y &&
    candidate.getMonth() === m - 1 &&
    candidate.getDate() === d
  );
}

export function getTodayIsoDate(timeZone: string = DEFAULT_TIMEZONE): string {
  try {
    return new Intl.DateTimeFormat('en-CA', {
      timeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
    }).format(new Date());
  } catch {
    return toIsoDate(new Date());
  }
}

export function parseIsoDate(isoDate: string): Date {
  if (!isValidIsoDate(isoDate)) {
    const now = new Date();
    return new Date(now.getFullYear(), now.getMonth(), now.getDate());
  }
  const [y, m, d] = isoDate.split('-').map(Number);
  return new Date(y, m - 1, d);
}

export function toIsoDate(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function getMondayIsoDate(isoDate: string): string {
  const date = parseIsoDate(isoDate);
  const day = date.getDay(); // 0 = Sun, 1 = Mon, ...
  const diffToMonday = day === 0 ? -6 : 1 - day;
  date.setDate(date.getDate() + diffToMonday);
  return toIsoDate(date);
}

export function formatFrenchFullDate(isoDate: string): string {
  const d = parseIsoDate(isoDate);
  const dayName = DAYS_LONG[d.getDay()];
  const dayNum = d.getDate();
  const monthName = MONTHS_LONG[d.getMonth()];
  const year = d.getFullYear();
  return `${dayName} ${dayNum} ${monthName} ${year}`;
}

export interface WeekDayInfo {
  isoDate: string;
  dayShort: string;
  dayNumber: number;
}

export function getWeekDaysFromMonday(mondayIsoDate: string): WeekDayInfo[] {
  const monday = parseIsoDate(mondayIsoDate);
  const result: WeekDayInfo[] = [];

  for (let i = 0; i < 7; i++) {
    const cur = new Date(monday);
    cur.setDate(monday.getDate() + i);
    const dayOfWeek = cur.getDay();
    result.push({
      isoDate: toIsoDate(cur),
      dayShort: DAYS_SHORT[dayOfWeek],
      dayNumber: cur.getDate(),
    });
  }
  return result;
}

export function formatWeekRangeTitle(mondayIsoDate: string): string {
  const monday = parseIsoDate(mondayIsoDate);
  const sunday = new Date(monday);
  sunday.setDate(monday.getDate() + 6);

  const startDay = monday.getDate();
  const endDay = sunday.getDate();
  const startMonth = MONTHS_LONG[monday.getMonth()];
  const endMonth = MONTHS_LONG[sunday.getMonth()];
  const endYear = sunday.getFullYear();

  if (monday.getMonth() === sunday.getMonth() && monday.getFullYear() === endYear) {
    return `Semaine du ${startDay} au ${endDay} ${endMonth} ${endYear}`;
  }
  if (monday.getFullYear() === endYear) {
    return `Semaine du ${startDay} ${startMonth} au ${endDay} ${endMonth} ${endYear}`;
  }
  return `Semaine du ${startDay} ${startMonth} ${monday.getFullYear()} au ${endDay} ${endMonth} ${endYear}`;
}
