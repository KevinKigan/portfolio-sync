require("dotenv").config({
  quiet: true,
});

const fs = require("fs");
const path = require("path");
const api = require("@actual-app/api");

async function main() {
  const originalLog = console.log;
  const dataDir = path.join(__dirname, "cache");
  const requiredVariables = ["ACTUAL_SERVER_URL", "ACTUAL_PASSWORD", "ACTUAL_SYNC_ID"];
  fs.mkdirSync(dataDir, { recursive: true });

  for (const variable of requiredVariables) {
    if (!process.env[variable]) {
      throw new Error(`Falta la variable de entorno ${variable}`);
    }
  }
  try {
    /*
     * Silenciamos stdout mientras trabaja @actual-app/api.
     * Si queremos conservar esos logs, los mandamos a stderr.
     */
    console.log = (...args) => {
      console.error(...args);
    };

    await api.init({
      dataDir: "./cache",
      serverURL: process.env.ACTUAL_SERVER_URL,
      password: process.env.ACTUAL_PASSWORD,
    });

    await api.downloadBudget(process.env.ACTUAL_SYNC_ID);

    const accounts = await api.getAccounts();
    const result = [];

    for (const account of accounts) {
      const balance = await api.getAccountBalance(account.id);

      result.push({
        id: account.id,
        name: account.name,
        offbudget: account.offbudget,
        closed: account.closed,
        balance: api.utils.integerToAmount(balance),
      });
    }

    /*
     * Cerramos Actual todavía con stdout redirigido,
     * porque shutdown también escribe logs.
     */
    await api.shutdown();

    /*
     * Restauramos stdout y emitimos UN SOLO JSON.
     */
    console.log = originalLog;

    console.log(
      JSON.stringify({
        accounts: result,
      }),
    );
  } finally {
    await api.shutdown();
  }
}

main().catch((error) => {
  console.error(error);
  process.exit(1);
});
