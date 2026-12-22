import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { PageHeader } from "@/components/layout/PageHeader";
import { MODULES } from "@/lib/modules";

type Props = { params: Promise<{ module: string }> };

export const dynamicParams = false;
export const generateStaticParams = () => MODULES.map(({ slug }) => ({ module: slug }));

const labelOf = async (params: Props["params"]) => {
  const { module: slug } = await params;
  return MODULES.find((m) => m.slug === slug)?.label;
};

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  return { title: await labelOf(params) };
}

/** Stands in for the parts of HRIS that are not built yet. Replace it with a real folder, e.g. (app)/employees. */
export default async function PlannedModulePage({ params }: Props) {
  const label = await labelOf(params);
  if (!label) {
    notFound();
  }
  return (
    <PageHeader title={label}>
      <p className="mt-2">This part of HRIS isn&apos;t available yet.</p>
    </PageHeader>
  );
}
