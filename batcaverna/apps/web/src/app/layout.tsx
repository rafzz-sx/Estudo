import type { Metadata } from "next";
import { Chakra_Petch, Inter } from "next/font/google";
import "./globals.css";
import "katex/dist/katex.min.css";

const chakraPetch = Chakra_Petch({
  subsets: ["latin"],
  weight: ["400", "500", "600", "700"],
  variable: "--font-chakra",
  display: "swap",
});

const inter = Inter({
  subsets: ["latin"],
  weight: ["400", "500", "600", "700"],
  variable: "--font-inter",
  display: "swap",
});

export const metadata: Metadata = {
  title: "BatCaverna",
  description:
    "Plataforma gamificada de estudos para EEAR, ESA, EAM, CN, EPCAR, EsPCEx, EFOMM, IME e ENEM. Banco de questões, simulados, bizus, ranking e muito mais.",
  keywords: [
    "concursos militares",
    "EEAR",
    "ESA",
    "EAM",
    "Colégio Naval",
    "EPCAR",
    "EsPCEx",
    "EFOMM",
    "IME",
    "ENEM",
    "banco de questões",
    "bizus",
    "simulados",
    "estudos",
    "BatCaverna",
  ],
  openGraph: {
    title: "BatCaverna",
    description:
      "Domine os concursos militares e o ENEM com a plataforma gamificada mais imersiva do Brasil.",
    type: "website",
    locale: "pt_BR",
    siteName: "BatCaverna",
  },
  robots: {
    index: true,
    follow: true,
  },
  manifest: "/manifest.json",
};

export const viewport = {
  themeColor: "#0B0B0F",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="pt-BR" className={`dark ${chakraPetch.variable} ${inter.variable}`}>
      <head>
        <meta name="apple-mobile-web-app-capable" content="yes" />
        <meta name="apple-mobile-web-app-status-bar-style" content="black-translucent" />
        <meta name="apple-mobile-web-app-title" content="BatCaverna" />
        <link rel="apple-touch-icon" href="/images/icon-192.png" />
      </head>
      <body className="antialiased">
        {children}
        <script
          dangerouslySetInnerHTML={{
            __html: `
              if ('serviceWorker' in navigator) {
                window.addEventListener('load', function() {
                  navigator.serviceWorker.register('/sw.js').catch(function(err) {
                    console.warn('SW registration failed:', err);
                  });
                });
              }
            `,
          }}
        />
      </body>
    </html>
  );
}
