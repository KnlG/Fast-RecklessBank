import { env } from "node:process";

export default {
  server: {
    proxy: { "/api/": env.BANK_API || "http://127.0.0.1:8080" },
  },
};
