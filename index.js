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
app.post("/api/speak", async (req, res) => {
  try {
    const { text } = req.body;

    if (!process.env.SARVAM_API_KEY) {
      return res.status(500).json({ error: "Sarvam API key missing" });
    }

    if (!text || !String(text).trim()) {
      return res.status(400).json({ error: "Text required" });
    }

    const speechText = String(text).trim();

    const languageCode = /[\\u0900-\\u097F]/.test(speechText)
      ? "hi-IN"
      : "en-IN";

    const response = await fetch("https://api.sarvam.ai/text-to-speech", {
      method: "POST",
      headers: {
        "api-subscription-key": process.env.SARVAM_API_KEY,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        text: speechText,
        model: "bulbul:v4-flash",
        speaker: languageCode === "hi-IN" ? "kabir_hi_conversational" : "dev_en_conversational",
        target_language_code: languageCode,
        pace: 0.95,
        speech_sample_rate: 44100,
        output_audio_codec: "mp3"
      })
    });

    if (!response.ok) {
      const error = await response.text();
      console.error("Sarvam error:", error);
      return res.status(response.status).json({
        error: "Sarvam voice generation failed",
        details: error
      });
    }

    const data = await response.json();

    if (!data.audios || !data.audios[0]) {
      return res.status(502).json({ error: "Sarvam returned no audio" });
    }

    const audio = Buffer.from(data.audios[0], "base64");

    res.set("Content-Type", "audio/mpeg");
    res.send(audio);

  } catch (error) {
    console.error("Sarvam voice error:", error.message);
    res.status(500).json({ error: "Voice server error" });
  }
});
  app.listen(PORT, "0.0.0.0", () => {
    console.log(`ULTRON AI running on port ${PORT}`);
  });
}

startServer().catch(console.error);

