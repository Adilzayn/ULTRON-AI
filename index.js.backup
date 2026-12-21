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

    if (!process.env.ELEVENLABS_API_KEY) {
      return res.status(500).json({ error: "ElevenLabs API key missing" });
    }

    if (!text) {
      return res.status(400).json({ error: "Text required" });
    }

    const response = await fetch(
      "https://api.elevenlabs.io/v1/text-to-speech/7b9mYhmnp0y2qSH1FnBL?output_format=mp3_44100_128",
      {
        method: "POST",
        headers: {
          "xi-api-key": process.env.ELEVENLABS_API_KEY,
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          text: String(text),
          model_id: "eleven_multilingual_v2"
        })
      }
    );

    if (!response.ok) {
      const error = await response.text();
      console.error("ElevenLabs error:", error);
      return res.status(response.status).json({
        error: "Voice generation failed",
        details: error
      });
    }

    const audio = Buffer.from(await response.arrayBuffer());

    res.set("Content-Type", "audio/mpeg");
    res.send(audio);

  } catch (error) {
    console.error("Voice error:", error);
    res.status(500).json({ error: "Voice server error" });
  }
});
  app.listen(PORT, "0.0.0.0", () => {
    console.log(`ULTRON AI running on port ${PORT}`);
  });
}

startServer().catch(console.error);

