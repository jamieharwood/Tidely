import { describe, expect, it } from "vitest";
import { parseCoordinates } from "../server/coords.ts";

describe("parseCoordinates", () => {
  it("parses comma-separated decimal degrees", () => {
    expect(parseCoordinates("51.3606, 1.0257")).toEqual({
      latitude: 51.3606,
      longitude: 1.0257,
    });
  });

  it("parses whitespace-separated coordinates", () => {
    expect(parseCoordinates("51.3606 1.0257")).toEqual({
      latitude: 51.3606,
      longitude: 1.0257,
    });
  });

  it("parses southern and western hemispheres", () => {
    expect(parseCoordinates("-33.8688, 151.2093")).toEqual({
      latitude: -33.8688,
      longitude: 151.2093,
    });
    expect(parseCoordinates("37.7749, -122.4194")).toEqual({
      latitude: 37.7749,
      longitude: -122.4194,
    });
  });

  it("rejects out-of-range values", () => {
    expect(parseCoordinates("91, 0")).toBeNull();
    expect(parseCoordinates("0, 181")).toBeNull();
  });

  it("returns null for place names", () => {
    expect(parseCoordinates("Whitstable")).toBeNull();
    expect(parseCoordinates("Herne Bay harbour")).toBeNull();
  });
});
