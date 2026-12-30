package com.example.openjarvis

data class ServerCodeTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultUrl: String,
    val officialUrl: String,
    val code: String
)

/**
 * Ready-to-run server code & launch commands so users can bring up live
 * OpenJarvis-compatible AI servers (Python FastAPI, Ollama, vLLM, SGLang, llama.cpp)
 * with zero hardcoded API keys.
 */
object OpenJarvisServerTemplates {

    val all: List<ServerCodeTemplate> = listOf(
        ServerCodeTemplate(
            id = "openjarvis_py",
            title = "OpenJarvis Server (Python FastAPI)",
            subtitle = "Servidor completo pronto para PC, VPS ou nuvem (Railway/Render/Cloud Run).",
            defaultUrl = "http://127.0.0.1:8000/v1",
            officialUrl = "https://fastapi.tiangolo.com/",
            code = """
# pip install fastapi uvicorn httpx
# export OPENJARVIS_TOKEN="troque_por_um_token_forte"
# export UPSTREAM_URL="http://127.0.0.1:11434/api/chat"
# uvicorn server:app --host 0.0.0.0 --port 8000

import os, httpx
from fastapi import FastAPI, Header, HTTPException
from pydantic import BaseModel

app = FastAPI(title="RAPHAEL OpenJarvis Server")
TOKEN = os.environ.get("OPENJARVIS_TOKEN", "")
UPSTREAM = os.environ.get("UPSTREAM_URL", "http://127.0.0.1:11434/api/chat")

class ChatReq(BaseModel):
    model: str = "qwen2.5:3b"
    messages: list[dict]
    temperature: float = 0.6

@app.get("/health")
async def health():
    return {"status": "ok", "service": "raphael-openjarvis"}

@app.post("/v1/chat/completions")
async def chat(req: ChatReq, authorization: str = Header(default="")):
    if TOKEN and authorization != f"Bearer {TOKEN}":
        raise HTTPException(status_code=401, detail="Unauthorized")
    async with httpx.AsyncClient(timeout=60) as client:
        r = await client.post(UPSTREAM, json={
            "model": req.model,
            "messages": req.messages,
            "stream": False,
            "options": {"temperature": req.temperature},
        })
        r.raise_for_status()
        text = r.json().get("message", {}).get("content", "")
    return {"choices": [{"message": {"role": "assistant", "content": text}}]}
            """.trimIndent()
        ),
        ServerCodeTemplate(
            id = "ollama",
            title = "Ollama (Local / PC)",
            subtitle = "Mais fácil para rodar modelos grátis sem pagar API.",
            defaultUrl = "http://127.0.0.1:11434",
            officialUrl = "https://ollama.com/download",
            code = """
# Instale em https://ollama.com/download
ollama pull qwen2.5:3b
ollama serve
# No Raphael (Engine > Ollama), use: http://127.0.0.1:11434
# Para acesso externo seguro, coloque atrás de HTTPS (Cloudflare Tunnel / Caddy).
            """.trimIndent()
        ),
        ServerCodeTemplate(
            id = "vllm",
            title = "vLLM (OpenAI-compatible GPU)",
            subtitle = "Alta velocidade em servidor com GPU NVIDIA.",
            defaultUrl = "http://127.0.0.1:8000/v1",
            officialUrl = "https://docs.vllm.ai/",
            code = """
# pip install vllm
python3 -m vllm.entrypoints.openai.api_server \
  --model Qwen/Qwen2.5-7B-Instruct \
  --host 127.0.0.1 \
  --port 8000
# Endpoint para colar no Raphael: http://127.0.0.1:8000/v1
            """.trimIndent()
        ),
        ServerCodeTemplate(
            id = "sglang",
            title = "SGLang (Cache rápido)",
            subtitle = "Ótimo para agentes ReAct e chamadas repetidas.",
            defaultUrl = "http://127.0.0.1:30000/v1",
            officialUrl = "https://github.com/sgl-project/sglang",
            code = """
# pip install "sglang[all]"
python3 -m sglang.launch_server \
  --model-path meta-llama/Llama-3.2-3B-Instruct \
  --host 127.0.0.1 \
  --port 30000
# Endpoint para colar no Raphael: http://127.0.0.1:30000/v1
            """.trimIndent()
        ),
        ServerCodeTemplate(
            id = "llamacpp",
            title = "llama.cpp (GGUF leve)",
            subtitle = "Ideal para rodar modelos quantizados com pouca RAM.",
            defaultUrl = "http://127.0.0.1:8080/v1",
            officialUrl = "https://github.com/ggml-org/llama.cpp",
            code = """
# Baixe um modelo .gguf e inicie:
./llama-server -m modelo-q4.gguf --host 127.0.0.1 --port 8080
# Endpoint para colar no Raphael: http://127.0.0.1:8080/v1
            """.trimIndent()
        )
    )
}
