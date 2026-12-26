package ggp.interpreter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/**
 * Analizador sintáctico: comprueba la gramática del capítulo 4 y arma el árbol de cada regla (RA-02).
 *
 * <p>Usa descenso recursivo: hay un método por cada parte de la gramática (sentencia, literal, átomo y
 * término) y unos llaman a otros, de lo general a lo particular.
 */
final class Parser {
    /** Tope de listas anidadas: evita que un archivo anómalo agote la pila de llamadas. */
    static final int MAX_NESTING = 500;

    private static final Set<String> CONNECTIVES = Set.of("<=", "not", "distinct", "or");

    private final List<Token> tokens;
    /** Paréntesis abiertos que aún no se cierran; el más reciente va primero. */
    private final Deque<Token> openLists = new ArrayDeque<>();
    /** Índice del siguiente token por leer. */
    private int position;

    private Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    static List<Rule> parse(List<Token> tokens) throws InvalidDescriptionException {
        Parser parser = new Parser(tokens);
        List<Rule> rules = new ArrayList<>();
        while (parser.position < tokens.size()) {
            rules.add(parser.parseSentence());
        }
        return List.copyOf(rules);
    }

    // ---- un método por cada parte de la gramática

    /** {@code sentencia ::= átomo | ( <= átomo literal* )} */
    private Rule parseSentence() throws InvalidDescriptionException {
        Token first = tokens.get(position);
        require(first.type() != Token.Type.CLOSE_PAREN, "Este paréntesis no cierra ninguna lista", first);
        if (!startsListWith("<=")) {
            return new Rule(parseAtom(), List.of());
        }
        openConnective();
        Atom head = parseAtom();
        return new Rule(head, parseLiterals());
    }

    /** Cero o más literales y el paréntesis que cierra la lista. */
    private List<Literal> parseLiterals() throws InvalidDescriptionException {
        List<Literal> literals = new ArrayList<>();
        while (!atListEnd()) {
            literals.add(parseLiteral());
        }
        closeList();
        return literals;
    }

    /** literal ::= átomo | ( not átomo ) | ( distinct término término ) | ( or literal+ ) */
    private Literal parseLiteral() throws InvalidDescriptionException {
        if (startsListWith("not")) {
            return parseNegative();
        }
        if (startsListWith("distinct")) {
            return parseDistinct();
        }
        if (startsListWith("or")) {
            return parseDisjunction();
        }
        return new Literal.Positive(parseAtom());
    }

    private Literal parseNegative() throws InvalidDescriptionException {
        Token connective = openConnective();
        require(!atListEnd(), "«not» necesita un átomo", connective);
        Atom atom = parseAtom();
        require(atListEnd(), "«not» niega un solo átomo", connective);
        closeList();
        return new Literal.Negative(atom);
    }

    private Literal parseDistinct() throws InvalidDescriptionException {
        Token connective = openConnective();
        List<Term> terms = parseTerms();
        require(terms.size() == 2, "«distinct» compara exactamente dos términos", connective);
        return new Literal.Distinct(terms.get(0), terms.get(1));
    }

    private Literal parseDisjunction() throws InvalidDescriptionException {
        Token connective = openConnective();
        require(!atListEnd(), "«or» necesita al menos un literal", connective);
        return new Literal.Disjunction(parseLiterals());
    }

    /** átomo ::= nombre | ( nombre término+ ) */
    private Atom parseAtom() throws InvalidDescriptionException {
        if (current().type() != Token.Type.OPEN_PAREN) {
            return new Atom(parseName(), List.of());
        }
        openList();
        Token name = parseName();
        return new Atom(name, parseArguments(name));
    }

    /** término ::= variable | nombre | ( nombre término+ ) */
    private Term parseTerm() throws InvalidDescriptionException {
        Token token = current();
        return switch (token.type()) {
            case VARIABLE -> {
                position++;
                yield new Term.Variable(token);
            }
            case OPEN_PAREN -> {
                openList();
                Token name = parseName();
                yield new Term.Function(name, parseArguments(name));
            }
            default -> new Term.Constant(parseName());
        };
    }

    /** Uno o más términos y el paréntesis que cierra la lista. */
    private List<Term> parseArguments(Token name) throws InvalidDescriptionException {
        require(!atListEnd(), "«" + name.text() + "» no tiene argumentos: se escribe sin paréntesis", name);
        return parseTerms();
    }

    private List<Term> parseTerms() throws InvalidDescriptionException {
        List<Term> terms = new ArrayList<>();
        while (!atListEnd()) {
            terms.add(parseTerm());
        }
        closeList();
        return terms;
    }

    /** Nombre de una relación, una función o una constante; las conectivas no pueden serlo. */
    private Token parseName() throws InvalidDescriptionException {
        Token token = current();
        String text = "«" + token.text() + "»";
        switch (token.type()) {
            case OPEN_PAREN -> throw error("Se esperaba un nombre y empieza otra lista", token);
            case CLOSE_PAREN -> throw error("Falta un nombre antes de cerrar la lista", token);
            case VARIABLE -> throw error(
                    "La variable " + text + " no puede ocupar el lugar de una relación o función", token);
            case IDENTIFIER -> require(!CONNECTIVES.contains(token.text()),
                    text + " es una conectiva y no puede usarse aquí", token);
        }
        position++;
        return token;
    }

    // ---- avance por los tokens

    /** Token por leer. Falla si el archivo terminó o si empieza una regla dentro de otra lista. */
    private Token current() throws InvalidDescriptionException {
        boolean nestedRule = !openLists.isEmpty() && startsListWith("<=");
        if (nestedRule && !hasMissingParentheses()) {
            throw error("Una regla «<=» no puede ir dentro de otra lista", tokens.get(position));
        }
        if (nestedRule || position == tokens.size()) {
            throw error("Falta cerrar el paréntesis que se abre aquí", openLists.peek());
        }
        return tokens.get(position);
    }

    /** Cuenta todo el archivo: con más aperturas que cierres, falta cerrar alguna lista. */
    private boolean hasMissingParentheses() {
        int balance = 0;
        for (Token token : tokens) {
            switch (token.type()) {
                case OPEN_PAREN -> balance++;
                case CLOSE_PAREN -> balance--;
                default -> { } // los demás tokens no abren ni cierran listas
            }
        }
        return balance > 0;
    }

    private boolean atListEnd() throws InvalidDescriptionException {
        return current().type() == Token.Type.CLOSE_PAREN;
    }

    /** Mira dos tokens adelante, sin avanzar: un paréntesis y la conectiva indicada. */
    private boolean startsListWith(String connective) {
        return position + 1 < tokens.size()
                && tokens.get(position).type() == Token.Type.OPEN_PAREN
                && tokens.get(position + 1).text().equals(connective);
    }

    /** Abre una lista que empieza con una conectiva y devuelve esa conectiva. */
    private Token openConnective() throws InvalidDescriptionException {
        openList();
        return tokens.get(position++);
    }

    private void openList() throws InvalidDescriptionException {
        Token parenthesis = tokens.get(position++);
        openLists.push(parenthesis);
        require(openLists.size() <= MAX_NESTING, "Hay más de " + MAX_NESTING + " listas anidadas", parenthesis);
    }

    private void closeList() {
        openLists.pop();
        position++;
    }

    // ---- errores

    private static void require(boolean condition, String message, Token place) throws InvalidDescriptionException {
        if (!condition) {
            throw error(message, place);
        }
    }

    private static InvalidDescriptionException error(String message, Token place) {
        return new InvalidDescriptionException(
                new Diagnostic(Diagnostic.Level.SYNTACTIC, message, place.line(), place.column()));
    }
}
