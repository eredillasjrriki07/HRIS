import type { ReactNode } from "react";
import { Button } from "./Button";

/** Tables scroll sideways on small screens instead of squeezing their columns. */
export function Table({ columns, children, minWidth = 800 }: { columns: ReactNode[]; children: ReactNode; minWidth?: number }) {
  return (
    <div className="relative overflow-x-auto">
      <table className="w-full text-left text-sm" style={{ minWidth }}>
        <thead>
          <tr className="h-10 border-b border-line bg-tint text-muted">
            {columns.map((column, i) => (
              <th key={i} scope="col" className="px-3 font-semibold first:pl-6 last:pr-6">
                {column}
              </th>
            ))}
          </tr>
        </thead>
        <tbody className="divide-y divide-line">{children}</tbody>
      </table>
    </div>
  );
}

export function Cell({ children, className = "" }: { children?: ReactNode; className?: string }) {
  return <td className={`px-3 py-2.5 first:pl-6 last:pr-6 ${className}`}>{children}</td>;
}

export function EmptyRow({ columns, children }: { columns: number; children: ReactNode }) {
  return (
    <tr>
      <td colSpan={columns} className="px-6 py-10 text-center text-muted">
        {children}
      </td>
    </tr>
  );
}

/** The header of a column that only holds buttons: named for screen readers, invisible otherwise. */
export function HiddenHeader({ children }: { children: string }) {
  return <span className="sr-only">{children}</span>;
}

interface PagerProps {
  noun: string;
  page: number;
  size: number;
  shown: number;
  total: number;
  onPage: (page: number) => void;
}

export function Pager({ noun, page, size, shown, total, onPage }: PagerProps) {
  const pages = Math.max(1, Math.ceil(total / size));
  return (
    <div className="flex min-h-11 flex-wrap items-center justify-between gap-3 border-t border-line px-6 py-1.5 text-sm text-muted">
      <p>{shown === 0 ? `0 ${noun}` : `${page * size + 1} to ${page * size + shown} of ${total} ${noun}`}</p>
      <div className="flex items-center gap-2">
        {pages > 1 && (
          <>
            <Button variant="text" size="small" disabled={page === 0} onClick={() => onPage(page - 1)}>
              Previous
            </Button>
            <Button variant="text" size="small" disabled={page + 1 >= pages} onClick={() => onPage(page + 1)}>
              Next
            </Button>
          </>
        )}
        <p>
          Page {page + 1} of {pages}
        </p>
      </div>
    </div>
  );
}
