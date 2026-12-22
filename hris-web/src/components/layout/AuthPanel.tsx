import { Logo } from "./Logo";

type Tile = [column: number, row: number, kind: "outline" | "filled" | "mint"];

const TOP: Tile[] = [
  [2, 0, "outline"], [3, 0, "filled"], [4, 0, "filled"], [5, 0, "outline"],
  [3, 1, "outline"], [4, 1, "outline"], [5, 1, "filled"],
];
const BOTTOM: Tile[] = [
  [5, 0, "outline"],
  [0, 1, "outline"], [2, 1, "outline"], [3, 1, "filled"], [4, 1, "filled"], [5, 1, "filled"],
  [0, 2, "filled"], [1, 2, "filled"], [2, 2, "mint"], [3, 2, "filled"], [4, 2, "outline"], [5, 2, "filled"],
];

/** Squares of 78 in a grid of 90. */
function Tiles({ tiles, rows, className }: { tiles: Tile[]; rows: number; className: string }) {
  return (
    <svg aria-hidden width={540} height={rows * 90} className={`absolute right-0 ${className}`}>
      {tiles.map(([column, row, kind]) => (
        <rect
          key={`${column}-${row}`}
          x={column * 90 + 6}
          y={row * 90 + 6}
          width={78}
          height={78}
          rx={10}
          className={
            kind === "outline" ? "fill-none stroke-forest-light stroke-2" : kind === "mint" ? "fill-mint" : "fill-forest-light"
          }
        />
      ))}
    </svg>
  );
}

/** The green left half of the sign-in pages; on small screens only its logo remains. */
export function AuthPanel() {
  return (
    <div className="relative overflow-hidden bg-forest px-6 py-5 lg:w-[41.7%] lg:shrink-0 lg:px-12 lg:py-[52px]">
      <div className="hidden lg:block">
        <Tiles tiles={TOP} rows={2} className="top-0" />
        <Tiles tiles={BOTTOM} rows={3} className="bottom-0" />
      </div>
      <div className="relative">
        <Logo />
      </div>
      <div className="absolute top-[46%] right-12 left-12 hidden lg:block">
        <p className="text-3xl leading-9 font-semibold text-white">Your one-stop HRIS</p>
        <p className="mt-4 max-w-md text-[19px] leading-[26px] text-leaf">
          Hiring, employee records, attendance, leave and payroll, from first interview to payday.
        </p>
      </div>
    </div>
  );
}
