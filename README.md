# TechChallenge for Scout24

Create an application to parse an input url and display:

- Html Version	
- Title	
- Headings	
- Internal Links	
- External Links	
- Login From

Also, for every link, we need to indicate what type of return code it has (for example -> 200, 300, etc.)

## Requirements

- Java 17
- Gradle

## Backend

It is a spring-boot application we can run with Scout24Application

For safety the service refuses urls (and does not check links) that resolve to loopback, private
or link-local addresses. To analyse pages on your own machine or network, start it with
`--urlcheck.allow-private-addresses=true`.

## Front-End

Angular application in the `web` folder, built with `@angular/build` (esbuild, Vite dev server)
and tested with Vitest. Needs Node.js 22.22 or later.

- `npm install`
- `npm start`: dev server on http://localhost:4200
- `npm test`: unit tests
- `npm run build`: production build in `web/dist`
