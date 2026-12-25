import { describe, expect, it } from "vitest";
import { formatPageTitle } from "../src/lib/pageTitle.ts";

describe("formatPageTitle", () => {
  it("includes the selected location name", () => {
    expect(formatPageTitle("Whitstable")).toBe("Tidely @ Whitstable");
    expect(formatPageTitle("Brighton")).toBe("Tidely @ Brighton");
  });

  it("trims surrounding whitespace from the location name", () => {
    expect(formatPageTitle("  Lyme Regis  ")).toBe("Tidely @ Lyme Regis");
  });

  it("falls back to Tidely when no location is selected", () => {
    expect(formatPageTitle(undefined)).toBe("Tidely");
    expect(formatPageTitle(null)).toBe("Tidely");
    expect(formatPageTitle("")).toBe("Tidely");
    expect(formatPageTitle("   ")).toBe("Tidely");
  });
});
