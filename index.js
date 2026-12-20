require("dotenv").config();

const express = require("express");
const cors = require("cors");

const app = express();

app.use(cors());
app.use(express.json());
app.use(express.static("public"));

const PORT = 3000;

async function startServer() {
  if (!process.env.GEMINI_API_KEY) {
    console.error("GEMINI_API_KEY missing in .env");
    process.exit(1);
  }

  const { GoogleGenAI } = await import("@google/genai");

  const ai = new GoogleGenAI({
    apiKey: process.env.GEMINI_API_KEY
  });

  app.post("/api/chat", async (req, res) => {
    try {
      const { message, history = [] } = req.body;

      if (!message) {
        return res.status(400).json({
          error: "Message is required"
        });
      }

      const contents = [];

      for (const item of history) {
        if (item.role === "user" || item.role === "model") {
          contents.push({
            role: item.role,
            parts: [{
              text: String(item.content || item.text || "")
            }]
          });
        }
      }

      contents.push({
        role: "user",
        parts: [{ text: String(message) }]
      });

      const response = await ai.models.generateContent({
        model: "gemini-3.5-flash-lite",
        contents,
        config: {
          systemInstruction:
            "You are ULTRON AI, a helpful personal AI assistant. Reply naturally in the user's language."
        }
      });

      res.json({
        reply: response.text || "मुझे कोई जवाब नहीं मिला।"
      });

    } catch (error) {
      console.error("Gemini API error:", error.message);
      res.status(500).json({
        error: "Gemini सेवा अभी उपलब्ध नहीं है।",
        details: error.message
      });
    }
  });

  app.listen(PORT, "0.0.0.0", () => {
    console.log(`ULTRON AI running on port ${PORT}`);
  });
}

startServer().catch(console.error);

