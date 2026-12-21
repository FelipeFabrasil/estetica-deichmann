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

export type WhatsAppImportContact = {
  name: string;
  phone: string;
};

export type WhatsAppImportPreview = {
  contacts: WhatsAppImportContact[];
};

export type ClientImportWhatsAppResult = {
  created: number;
  matched: number;
  skippedDuplicate: number;
  skippedFelipe: number;
  skippedInvalid: number;
  fetched: number;
  message: string;
};

export type PackageStatus = "ativo" | "pausado" | "concluido";

export type PackageTemplate = {
  id: string;
  name: string;
  sessionCount: number;
  procedureId?: string | null;
  procedureName?: string | null;
  notes?: string | null;
  active: boolean;
};

export type ClientPackage = {
  id: string;
  clientId: string;
  clientName: string;
  clientWhatsapp: string;
  packageTemplateId: string;
  packageName: string;
  procedureId?: string | null;
  procedureName?: string | null;
  status: PackageStatus;
  startedAt: string;
  pausedAt?: string | null;
  sessionsTotal: number;
  sessionsUsed: number;
  daysPaused?: number | null;
  notes?: string | null;
};

export type PackageFollowUp = {
  thresholdDays: number;
  count: number;
  items: ClientPackage[];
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
  packages: ClientPackage[];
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
  appointmentClientId: string;
  clientName: string;
  procedureName: string;
  appointmentStartAt: string;
  reminderScheduledFor?: string | null;
  reminderStatus: ReminderStatus;
  reminderError?: string | null;
  reminderSentAt?: string | null;
  recipientClientId: string;
  recipientClientName: string;
  recipientWhatsapp: string;
};

/** Clinic policy: send WhatsApp reminder N days before the appointment at sendTime. */
export type ReminderSettings = {
  daysBefore: number;
  sendTime: string;
  updatedAt?: string | null;
  rescheduledCount?: number | null;
};

export type MessageTemplate = {
  code: string;
  body: string;
  updatedAt?: string | null;
};

export type BirthdaySend = {
  id: string;
  clientId: string;
  clientName: string;
  clientWhatsapp: string;
  year: number;
  status: ReminderStatus;
  messageBody: string;
  error?: string | null;
  sentAt?: string | null;
  createdAt?: string | null;
};

export type CampaignSummary = {
  id: string;
  title: string;
  messageBody: string;
  procedureId?: string | null;
  procedureName?: string | null;
  totalRecipients: number;
  sentCount: number;
  failedCount: number;
  pendingCount: number;
  createdAt?: string | null;
};

export type CampaignRecipient = {
  id: string;
  clientId: string;
  clientName: string;
  clientWhatsapp: string;
  status: ReminderStatus;
  messageBody: string;
  error?: string | null;
  sentAt?: string | null;
};

export type CampaignDetail = {
  id: string;
  title: string;
  messageBody: string;
  procedureId?: string | null;
  procedureName?: string | null;
  createdAt?: string | null;
  recipients: CampaignRecipient[];
};

/** Evolution WhatsApp instance connection for Carol's clinic number. */
export type WhatsAppConnectionStatus =
  | "conectado"
  | "aguardando_qr"
  | "desconectado"
  | "nao_configurado";

export type WhatsAppStatus = {
  status: WhatsAppConnectionStatus;
  phoneNumber?: string | null;
  instanceName?: string | null;
  configured: boolean;
  message?: string | null;
};

export type WhatsAppConnectResponse = {
  status: WhatsAppConnectionStatus;
  qrBase64?: string | null;
  pairingCode?: string | null;
  phoneNumber?: string | null;
  instanceName?: string | null;
  message?: string | null;
};
