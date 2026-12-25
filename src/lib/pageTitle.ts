export function formatPageTitle(locationName?: string | null): string {
  const name = locationName?.trim() ?? "";
  return name ? `Tidely @ ${name}` : "Tidely";
}
