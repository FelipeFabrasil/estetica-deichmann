export type AppointmentStatus =
  | "agendado"
  | "confirmado"
  | "concluido"
  | "cancelado"
  | "no-show";

export type ReminderStatus =
  | "pendente"
  | "enviado"
  | "falhou"
  | "cancelado"
  | "n/a";

export type Client = {
  id: string;
  name: string;
  whatsapp: string;
  email?: string | null;
  birthDate?: string | null;
  notes?: string | null;
  lastAppointmentLabel?: string | null;
};

export type ClientDetail = Client & {
  history: {
    appointmentId: string;
    startAt: string;
    procedureName: string;
    status: string;
    treatmentNotes?: string | null;
    nextRecommendation?: string | null;
  }[];
};

export type Procedure = {
  id: string;
  name: string;
  category?: string | null;
  durationMinutes: number;
  basePrice?: number | null;
  active: boolean;
  internalNotes?: string | null;
};

export type WorkHours = {
  dayOfWeek: number;
  startTime: string;
  endTime: string;
  active: boolean;
};

export type TimeBlock = {
  id: string;
  startAt: string;
  endAt: string;
  reason: string;
};

export type Professional = {
  id: string;
  name: string;
  workHours: WorkHours[];
  blocks: TimeBlock[];
};

export type Appointment = {
  id: string;
  clientId: string;
  clientName: string;
  clientWhatsapp: string;
  procedureId: string;
  procedureName: string;
  professionalId: string;
  professionalName: string;
  startAt: string;
  endAt: string;
  durationMinutes: number;
  status: AppointmentStatus;
  observations?: string | null;
  treatmentNotes?: string | null;
  nextRecommendation?: string | null;
  cancelReason?: string | null;
  reminderStatus: ReminderStatus;
  reminderScheduledFor?: string | null;
  reminderSentAt?: string | null;
  reminderError?: string | null;
};

export type AgendaResponse = {
  appointments: {
    id: string;
    startAt: string;
    endAt: string;
    clientName: string;
    procedureName: string;
    status: AppointmentStatus;
    reminderStatus: ReminderStatus;
  }[];
  blocks: {
    id: string;
    startAt: string;
    endAt: string;
    reason: string;
  }[];
  failedRemindersCount: number;
};

export type ReminderItem = {
  appointmentId: string;
  clientName: string;
  procedureName: string;
  appointmentStartAt: string;
  reminderScheduledFor?: string | null;
  reminderStatus: ReminderStatus;
  reminderError?: string | null;
  reminderSentAt?: string | null;
};
