import type { Config } from "tailwindcss";

const config: Config = {
  // Class strategy only — never auto-enable dark: via prefers-color-scheme
  darkMode: "class",
  content: [
    "./src/pages/**/*.{js,ts,jsx,tsx,mdx}",
    "./src/components/**/*.{js,ts,jsx,tsx,mdx}",
    "./src/app/**/*.{js,ts,jsx,tsx,mdx}",
  ],
  theme: {
    extend: {
      fontFamily: {
        brand: ['"Great Vibes"', "cursive"],
        display: ['"Source Sans 3"', "Segoe UI", "sans-serif"],
        body: ['"Source Sans 3"', "Segoe UI", "sans-serif"],
      },
    },
  },
  plugins: [],
};
export default config;
