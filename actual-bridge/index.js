const path = require("path");

require("dotenv").config({
  path: path.join(__dirname, "..", ".env"),
  quiet: true,
});

const fs = require("fs");
const api = require("@actual-app/api");

async function main() {
  const originalLog = console.log;
  const dataDir = path.join(__dirname, "cache");

  const requiredVariables = ["ACTUAL_SERVER_URL", "ACTUAL_PASSWORD", "ACTUAL_SYNC_ID"];

  const command = process.argv[2];

  fs.mkdirSync(dataDir, {
    recursive: true,
  });

  for (const variable of requiredVariables) {
    if (!process.env[variable]) {
      throw new Error(`Falta la variable de entorno ${variable}`);
    }
  }

  let result;

  try {
    /*
     * @actual-app/api escribe información por console.log.
     *
     * La redirigimos a stderr para que stdout contenga
     * exclusivamente el JSON que posteriormente consumirá Java.
     */
    console.log = (...args) => {
      console.error(...args);
    };

    await api.init({
      dataDir,
      serverURL: process.env.ACTUAL_SERVER_URL,
      password: process.env.ACTUAL_PASSWORD,
    });

    await api.downloadBudget(process.env.ACTUAL_SYNC_ID);

    switch (command) {
      case "get-accounts": {
        result = await getAccounts();
        break;
      }

      case "apply-adjustment": {
        const accountId = process.argv[3];
        const portfolioValue = process.argv[4];
        const month = process.argv[5];

        if (!accountId) {
          throw new Error("Falta accountId para apply-adjustment");
        }

        if (!portfolioValue) {
          throw new Error("Falta portfolioValue para apply-adjustment");
        }

        if (!month) {
          throw new Error("Falta month para apply-adjustment");
        }

        result = await applyAdjustment(accountId, portfolioValue, month);

        break;
      }

      default: {
        throw new Error(`Comando desconocido: ${command}`);
      }
    }
  } finally {
    /*
     * shutdown también genera mensajes,
     * así que mantenemos console.log redirigido
     * hasta que Actual haya terminado.
     */
    await api.shutdown();

    console.log = originalLog;
  }

  /*
   * ÚNICA salida por stdout.
   */
  console.log(JSON.stringify(result));
}

async function getAccounts() {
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

  return {
    accounts: result,
  };
}

async function applyAdjustment(accountId, portfolioValue, month) {
  const targetAmount = api.utils.amountToInteger(Number(portfolioValue));

  const adjustmentDate = getAdjustmentDate(month);

  /*
   * Saldo de Actual exactamente a la fecha
   * que estamos sincronizando.
   */
  const balanceBeforeRaw = await api.getAccountBalance(accountId, adjustmentDate);

  const importedId = `portfolio-sync:${accountId}:${month}`;

  const transactions = await api.getTransactions(accountId, getFirstDayOfMonth(month), getLastDayOfMonth(month));

  const previousAdjustment = transactions.find((transaction) => transaction.imported_id === importedId);

  const previousAdjustmentAmount = previousAdjustment ? previousAdjustment.amount : 0;

  /*
   * IMPORTANTE:
   *
   * Solo quitamos el ajuste anterior del saldo
   * si ese ajuste está incluido realmente en
   * balanceBeforeRaw.
   *
   * Como las fechas tienen formato YYYY-MM-DD,
   * podemos compararlas directamente.
   */
  const previousAdjustmentIsIncluded = previousAdjustment && previousAdjustment.date <= adjustmentDate;

  const balanceWithoutAdjustment = previousAdjustmentIsIncluded ? balanceBeforeRaw - previousAdjustmentAmount : balanceBeforeRaw;

  /*
   * Ajuste TOTAL que debe existir para este mes.
   */
  const desiredAdjustment = targetAmount - balanceWithoutAdjustment;

  if (previousAdjustment && previousAdjustmentAmount === desiredAdjustment && previousAdjustment.date === adjustmentDate) {
    return {
      accountId,

      actualBefore: api.utils.integerToAmount(balanceBeforeRaw),

      portfolioValue: api.utils.integerToAmount(targetAmount),

      previousAdjustment: api.utils.integerToAmount(previousAdjustmentAmount),

      adjustment: api.utils.integerToAmount(desiredAdjustment),

      actualAfter: api.utils.integerToAmount(balanceBeforeRaw),

      applied: false,
      reason: "ALREADY_UP_TO_DATE",
    };
  }

  if (!previousAdjustment && desiredAdjustment === 0) {
    return {
      accountId,

      actualBefore: api.utils.integerToAmount(balanceBeforeRaw),

      portfolioValue: api.utils.integerToAmount(targetAmount),

      previousAdjustment: 0,
      adjustment: 0,

      actualAfter: api.utils.integerToAmount(balanceBeforeRaw),

      applied: false,
      reason: "ZERO_ADJUSTMENT",
    };
  }

  let operation;

  console.log("El mes con el que estamos trabajando en index.js es: ", month);

  if (previousAdjustment) {
    /*
     * Modificamos SIEMPRE la misma transacción.
     */
    await api.updateTransaction(previousAdjustment.id, {
      date: adjustmentDate,
      amount: desiredAdjustment,
      notes: `Ajuste de valoración Portfolio Performance - ${month}`,
      cleared: true,
    });

    operation = "UPDATED";
  } else {
    const importResult = await api.importTransactions(
      accountId,
      [
        {
          date: adjustmentDate,
          amount: desiredAdjustment,
          payee_name: "Portfolio Performance",
          notes: `Ajuste de valoración Portfolio Performance - ${month}`,
          imported_id: importedId,
          cleared: true,
        },
      ],
      {
        defaultCleared: true,
        reimportDeleted: true,
      },
    );

    if (importResult.errors?.length > 0) {
      throw new Error(`Error importando ajuste: ${JSON.stringify(importResult.errors)}`);
    }

    operation = "CREATED";
  }

  await api.sync();

  const balanceAfterRaw = await api.getAccountBalance(accountId, adjustmentDate);

  return {
    accountId,

    actualBefore: api.utils.integerToAmount(balanceBeforeRaw),

    portfolioValue: api.utils.integerToAmount(targetAmount),

    previousAdjustment: api.utils.integerToAmount(previousAdjustmentAmount),

    adjustment: api.utils.integerToAmount(desiredAdjustment),

    actualAfter: api.utils.integerToAmount(balanceAfterRaw),

    applied: true,
    operation,
  };
}

function getFirstDayOfMonth(month) {
  return `${month}-01`;
}

function getLastDayOfMonth(month) {
  const [year, monthNumber] = month.split("-").map(Number);

  const date = new Date(Date.UTC(year, monthNumber, 0));

  return date.toISOString().slice(0, 10);
}

function getAdjustmentDate(month) {
  const today = new Date().toISOString().slice(0, 10);

  const currentMonth = today.substring(0, 7);

  if (month === currentMonth) {
    return today;
  }

  return getLastDayOfMonth(month);
}

main().catch((error) => {
  console.error(error);
  process.exit(1);
});
