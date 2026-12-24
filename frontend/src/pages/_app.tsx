import type { AppProps } from "next/app";
import Head from "next/head";
import { MantineProvider } from "@mantine/core";
import "@mantine/core/styles.css";
import "@/styles/globals.css";

export default function App({ Component, pageProps }: AppProps) {
  return (
    <MantineProvider>
      <Head>
        <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover" />
        <title>ERP System - Dashboard</title>
        <link rel="icon" type="image/x-icon" href="/assets/img/login/mp-logo.png" />
      </Head>
      <Component {...pageProps} />
    </MantineProvider>
  );
}
