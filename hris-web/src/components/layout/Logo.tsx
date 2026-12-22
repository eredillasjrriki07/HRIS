import { UsersRound } from "lucide-react";

export function Logo() {
  return (
    <span className="flex items-center gap-2.5 text-lg font-semibold text-white">
      <span className="flex size-8 items-center justify-center rounded-lg bg-mint text-forest">
        <UsersRound aria-hidden size={18} />
      </span>
      HRIS
    </span>
  );
}
