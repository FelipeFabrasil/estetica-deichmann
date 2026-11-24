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
    description: "Modelos e contratos de sessões",
  },
  {
    href: "/pacotes/pausados",
    label: "Pausados",
    description: "Fila de retorno — pacotes parados",
  },
  {
    href: "/profissional",
    label: "Profissional",
    description: "Horários e bloqueios",
  },
  {
    href: "/lembretes",
    label: "Lembretes",
    description: "WhatsApp 24h e aniversários",
  },
  {
    href: "/campanhas",
    label: "Campanhas",
    description: "Ofertas e mensagens manuais",
  },
];
