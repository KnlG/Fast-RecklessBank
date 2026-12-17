export class ApiError extends Error {
  rejected = false;
}

export async function request<T = unknown>(
  path = "",
  options?: RequestInit,
): Promise<T> {
  const response = await fetch("/api/accounts" + path, options);
  const data = await response.json().catch(() => null);
  if (!response.ok || !data) {
    const error = new ApiError(
      Object.values(data?.details || {})[0] ||
        data?.message ||
        "Bank service unavailable. Check the connection.",
    );
    error.rejected =
      response.status >= 400 &&
      response.status < 500 &&
      response.status !== 408 &&
      !!data?.code;
    throw error;
  }
  return data;
}

// Capture the exact request once so an uncertain result can be retried safely.
export function createOperation(
  path: string,
  body: { name: string } | { amount: string; toAccountId?: string },
) {
  const started = Date.now();
  const options = {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "Idempotency-Key": crypto.randomUUID(),
    },
    body: JSON.stringify(body),
  };

  return async () => {
    if (Date.now() - started >= 60 * 60 * 1000) {
      throw Error(
        "Retry window expired. Close this form and check your accounts.",
      );
    }
    return request(path, { ...options, signal: AbortSignal.timeout(30000) });
  };
}
