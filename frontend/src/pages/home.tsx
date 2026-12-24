import Head from "next/head";

export default function HomePage() {
  return (
    <>
      <Head>
        <title>Home - ERP System</title>
      </Head>
      <div className="home-container">
        <div className="home-card">
          <h1>ERP System</h1>
          <p>Welcome to the ERP System Portal.</p>
        </div>
      </div>
    </>
  );
}
