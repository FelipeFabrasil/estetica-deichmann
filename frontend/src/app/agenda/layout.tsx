import { Suspense } from "react";
import { SkeletonList } from "@/components/ui";

export default function AgendaLayout({ children }: { children: React.ReactNode }) {
  return <Suspense fallback={<SkeletonList />}>{children}</Suspense>;
}
