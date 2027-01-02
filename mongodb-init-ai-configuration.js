// MongoDB скрипт для створення AI конфігурації
// Використання: mongosh <database_name> mongodb-init-ai-configuration.js
// або через MongoDB Compass: виконати цей скрипт в консолі

db.aiConfigurations.insertOne({
    _id: "68c3c80febdd578875ce91aa",
    name: "Default AI Configuration",
    model: "OPENAI_GPT_o3_MINI",
    creativityLevel: "BALANCED",
    chatMemoryLimit: 25,
    chatMemoryExpirationInDays: 90,
    active: true,
    systemMessageTemplate: "You are a helpful AI assistant. Provide clear, accurate, and helpful responses.",
    parameters: {}
});

print("AI Configuration created successfully with ID: 68c3c80febdd578875ce91aa");
