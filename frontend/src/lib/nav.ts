export type NavItem = {
  href: string;
  label: string;
  description: string;
};

/** Main areas — shared by sidebar, mobile nav, and home cards. */
export const mainNav: NavItem[] = [
  {
    href: "/agenda",
    label: "Agenda",
    description: "Horários do dia e da semana",
  },
  {
    href: "/clientes",
    label: "Clientes",
    description: "Cadastro e histórico",
  },
  {
    href: "/procedimentos",
    label: "Procedimentos",
    description: "Catálogo e duração",
  },
  {
    href: "/pacotes",
    label: "Pacotes",
    description: "Clientes com pacote ativo ou pausado",
  },
  {
    href: "/profissional",
    label: "Profissional",
    description: "Horários e bloqueios",
  },
  {
    href: "/lembretes",
    label: "Lembretes",
    description: "WhatsApp de agendamentos e aniversários",
  },
  {
    href: "/campanhas",
    label: "Campanhas",
    description: "Ofertas e mensagens manuais",
  },
];
