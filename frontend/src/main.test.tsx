import { screen } from "@testing-library/react";
import { act } from "react";

describe("entry point", () => {
  it("[FOUND-AC-08] mounts the app into #root when the page loads", async () => {
    document.body.innerHTML = '<div id="root"></div>';

    await act(async () => {
      await import("./main.tsx");
    });

    expect(screen.getByRole("heading", { level: 1, name: "Plainledger" })).toBeInTheDocument();
    expect(screen.getByText("Show the real numbers, not the flattering ones.")).toBeInTheDocument();
  });
});
