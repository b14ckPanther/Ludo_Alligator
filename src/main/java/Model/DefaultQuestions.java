package Model;

import java.util.ArrayList;
import java.util.List;

/**
 * The 40 questions the bank starts with on first launch, 13 or 14 per level
 * (SRS 2.1.8). They are about the topics of our course: development methods,
 * requirements, reviews, architecture, testing and maintenance. The admin can edit
 * or delete them in the wizard.
 */
final class DefaultQuestions {
    private DefaultQuestions() { }

    static List<Question> all() {
        List<Question> list = new ArrayList<>();
        QuestionLevel e = QuestionLevel.EASY;
        QuestionLevel m = QuestionLevel.MEDIUM;
        QuestionLevel h = QuestionLevel.HARD;

        add(list, e, "Design patterns", "Which pattern makes sure a class has only one instance?",
                "Singleton", "Observer", "Factory", "Adapter");
        add(list, e, "MVC", "In MVC, which part holds the data and the rules of the program?",
                "Model", "View", "Controller", "Router");
        add(list, e, "Scrum", "Who is responsible for the product backlog in Scrum?",
                "Product Owner", "Scrum Master", "The developers", "The customer");
        add(list, e, "Testing", "Which kind of test checks one class or method on its own?",
                "Unit test", "System test", "Acceptance test", "Load test");
        add(list, e, "UML", "In a UML class diagram, what does an arrow with a hollow triangle show?",
                "Inheritance", "Composition", "Dependency", "A message");
        add(list, e, "Git", "Which Git command sends your local commits to the remote repository?",
                "git push", "git pull", "git commit", "git clone");
        add(list, e, "Requirements", "\"The system shall answer within 2 seconds\" is which kind of requirement?",
                "Non-functional", "Functional", "User story", "Use case");
        add(list, e, "Scrum", "What is the longest a Sprint can be in Scrum?",
                "One month", "One week", "Three months", "Six months");
        add(list, e, "Testing", "Which testing is done without looking at the code?",
                "Black-box testing", "White-box testing", "Code review", "Static analysis");
        add(list, e, "Design patterns", "Which pattern lets objects be told when another object changes?",
                "Observer", "Builder", "Proxy", "Facade");

        add(list, m, "Design patterns", "Which pattern lets you change an algorithm while the program runs by swapping objects?",
                "Strategy", "Template Method", "Decorator", "Singleton");
        add(list, m, "Design patterns", "Which pattern builds a complex object step by step?",
                "Builder", "Prototype", "Adapter", "Composite");
        add(list, m, "Testing", "What does regression testing check?",
                "That old features still work after a change", "That the system handles many users",
                "That the code follows the style guide", "That users like the interface");
        add(list, m, "Quality", "Which metric counts the independent paths through a piece of code?",
                "Cyclomatic complexity", "Lines of code", "Coupling", "Depth of inheritance");
        add(list, m, "Requirements", "In IEEE 830, what does SRS stand for?",
                "Software Requirements Specification", "System Release Schedule",
                "Software Review Summary", "Standard Requirements Sheet");
        add(list, m, "Design", "What do low coupling and high cohesion mean?",
                "Modules depend little on each other and each does one job",
                "Modules share many global variables", "Every class does many unrelated jobs",
                "All the code is in one class");
        add(list, m, "Scrum", "What does the team do in the Sprint Retrospective?",
                "Looks at how it worked and what to improve", "Shows the product to the customer",
                "Adds new items to the product backlog", "Writes the code for the next sprint");
        add(list, m, "Testing", "What is equivalence partitioning?",
                "Splitting inputs into groups that should behave the same", "Testing every possible input",
                "Running all tests in parallel", "Testing two versions of the program side by side");
        add(list, m, "UML", "In a sequence diagram, what shows the time an object is busy with a call?",
                "Activation bar", "Swimlane", "Guard condition", "Fork node");
        add(list, m, "Design patterns", "Which pattern stands in front of an object to control access to it?",
                "Proxy", "Adapter", "Bridge", "Memento");

        add(list, h, "Design principles", "Which SOLID principle says a subclass must work wherever its base class is used?",
                "Liskov Substitution", "Open-Closed", "Interface Segregation", "Dependency Inversion");
        add(list, h, "Testing", "Which coverage needs every condition in a decision to be both true and false at least once?",
                "Condition coverage", "Statement coverage", "Function coverage", "Line coverage");
        add(list, h, "Design patterns", "How is Decorator different from adding behavior with inheritance?",
                "It adds behavior to one object while the program runs", "It adds behavior to every object of the class at compile time",
                "It only works on final classes", "It copies the object before changing it");
        add(list, h, "Quality", "In McCall's quality model, which factor is about moving the software to another platform?",
                "Portability", "Reliability", "Usability", "Integrity");
        add(list, h, "Requirements", "Which quality of a requirement means it can be checked by a test?",
                "Verifiable", "Traceable", "Modifiable", "Ranked");
        add(list, h, "Process models", "In the V-model, which test level belongs to the requirements analysis phase?",
                "Acceptance testing", "Unit testing", "Integration testing", "Component testing");
        add(list, h, "Design patterns", "Which pattern turns a request into an object, so it can be queued or undone?",
                "Command", "Chain of Responsibility", "Visitor", "State");
        add(list, h, "Testing", "What does mutation testing measure?",
                "How well the tests find small changes made to the code", "How fast the code runs",
                "How many users the system can serve", "How much memory the tests use");
        add(list, h, "Architecture", "In a strictly layered architecture, which layers may a layer use?",
                "Only the layer right below it", "Any other layer", "Only the top layer",
                "Only layers that share its database");
        add(list, h, "Scrum", "What does a sprint burndown chart show?",
                "The work left in the sprint over time", "The number of bugs per module",
                "Each developer's working hours", "The code coverage of every build");

        // added in iteration 3: development methods, requirements, reviews, architecture, testing, maintenance
        add(list, e, "Process models", "Which process model finishes each phase completely before the next one starts?",
                "Waterfall", "Scrum", "Spiral", "Kanban");
        add(list, e, "Reviews", "In a formal inspection, who leads the meeting and keeps it on track?",
                "The moderator", "The author", "The scribe", "The customer");
        add(list, h, "Process models", "What decides what is done in each loop of the Spiral model?",
                "An analysis of the risks", "The length of the user manual",
                "The number of developers on the team", "The order of the classes in the code");
        add(list, e, "Architecture", "In a client-server architecture, which side waits for requests and answers them?",
                "The server", "The client", "The keyboard", "The user");
        add(list, h, "Architecture", "In a pipe-and-filter architecture, how do the filters work together?",
                "Each one reads a stream of data, changes it and passes it on to the next",
                "They all read and write one shared database", "A central controller calls each one in turn",
                "Each one sends events to all the others");
        add(list, h, "Maintenance", "Which of Lehman's laws says a program's structure gets worse with every change unless work is done to keep it clean?",
                "Increasing complexity", "Continuing change", "Conservation of familiarity", "Self regulation");
        add(list, m, "Reviews", "What is the main goal of a code review?",
                "To find defects early, before testing", "To measure how fast the program runs",
                "To decide who wrote the most code", "To replace the unit tests");
        add(list, m, "Testing", "What does branch coverage ask for in white-box testing?",
                "Every branch of every decision runs at least once", "Every input value is tried",
                "Every path through the program runs", "Every class has a test file");
        add(list, m, "Requirements", "Which way of finding requirements watches users while they do their real work?",
                "Observation", "Questionnaire", "Prototyping", "Brainstorming");
        add(list, e, "Maintenance", "Changing software so it runs on a new operating system is which kind of maintenance?",
                "Adaptive", "Corrective", "Perfective", "Preventive");
        return list;
    }

    /** The right answer is written first here and put on a different letter for each question. */
    private static void add(List<Question> list, QuestionLevel level, String topic, String text,
                            String right, String wrong1, String wrong2, String wrong3) {
        int id = list.size() + 1;
        int correct = (id * 3) % Question.ANSWERS;
        List<String> answers = new ArrayList<>(List.of(wrong1, wrong2, wrong3));
        answers.add(correct, right);
        list.add(new Question(id, level, topic, text, answers, correct));
    }
}
