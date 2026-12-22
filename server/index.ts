import { createApp } from "./app.ts";

const port = Number(process.env.PORT) || 3000;
const host = process.env.HOST || "0.0.0.0";

const app = createApp();
app.listen(port, host, () => {
  console.log(`Tidely listening on http://${host}:${port}`);
});
