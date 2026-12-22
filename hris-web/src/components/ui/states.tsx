import { messageFor } from "@/lib/errors";
import { Banner } from "./Banner";
import { Button } from "./Button";

export function Loading() {
  return (
    <p role="status" className="py-6 text-muted">
      Loading…
    </p>
  );
}

export function LoadError({ error, onRetry }: { error: unknown; onRetry: () => void }) {
  return (
    <Banner
      kind="error"
      action={
        <Button variant="secondary" size="small" onClick={onRetry}>
          Try again
        </Button>
      }
    >
      {messageFor(error)}
    </Banner>
  );
}
