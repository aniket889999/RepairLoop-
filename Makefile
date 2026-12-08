.PHONY: help dev-api dev-api-mysql dev-web reset-dev-db test test-api test-web smoke up down logs

help:            ## Show this help
	@grep -E '^[a-z-]+:.*##' $(MAKEFILE_LIST) | awk -F':.*## ' '{printf "  make %-14s %s\n", $$1, $$2}'

dev-api:         ## Run the API on :8080 with a zero-setup H2 database
	cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=h2

dev-api-mysql:   ## Run the API against a local MySQL (DB_URL/DB_USERNAME/DB_PASSWORD)
	cd backend && ./mvnw spring-boot:run

dev-web:         ## Run the React dev server on :5173 (proxies /api to :8080)
	cd frontend && npm install && npm run dev

reset-dev-db:    ## Delete the local H2 database so the next dev-api start reloads fresh demo data
	rm -f backend/data/repairloop.mv.db backend/data/repairloop.trace.db
	@echo "Local H2 database removed. Run 'make dev-api' to recreate it with demo data."

test: test-api test-web ## Run all automated tests

test-api:        ## Backend unit + integration tests
	cd backend && ./mvnw -B verify

test-web:        ## Frontend typecheck, unit tests and production build
	cd frontend && npm ci && npm run typecheck && npm test && npm run build

smoke:           ## End-to-end API smoke test against a running backend
	scripts/smoke-test.sh $${API_URL:-http://localhost:8080}

up:              ## Start MySQL + API + web with Docker Compose
	@test -f .env || cp .env.example .env
	docker compose up --build -d
	@echo "App: http://localhost:3000  API docs: http://localhost:8080/swagger-ui.html"

down:            ## Stop the Docker stack
	docker compose down

logs:            ## Follow the Docker logs
	docker compose logs -f
