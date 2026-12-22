import { expect, it } from "vitest";
import { describeBrowser, startOfLocalDay } from "./format";

it("covers the whole of the last day", () => {
  expect(startOfLocalDay("2026-12-31")).toBe(new Date(2026, 11, 31).toISOString());
  expect(startOfLocalDay("2026-12-31", 1)).toBe(new Date(2027, 0, 1).toISOString());
  expect(startOfLocalDay("")).toBeUndefined();
  expect(startOfLocalDay("0002-01-01")).toBeUndefined();
});

it("recognizes common browsers", () => {
  const edge = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Safari/537.36 Edg/140.0";
  const iphone = "Mozilla/5.0 (iPhone; CPU iPhone OS 19_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/19.0 Mobile/15E148 Safari/604.1";
  expect(describeBrowser(edge)).toEqual({ name: "Edge on Windows", mobile: false });
  expect(describeBrowser(iphone)).toEqual({ name: "Safari on iPhone", mobile: true });
  expect(describeBrowser(null).name).toBe("Unknown device");
});
