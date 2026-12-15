package edu.kit.cbc.common.corc;

import de.uka.ilkd.key.control.KeYEnvironment;
import de.uka.ilkd.key.proof.Goal;
import de.uka.ilkd.key.proof.Proof;
import de.uka.ilkd.key.proof.io.ProblemLoaderException;
import de.uka.ilkd.key.proof.io.ProofSaver;
import de.uka.ilkd.key.rule.IBuiltInRuleApp;
import de.uka.ilkd.key.settings.ChoiceSettings;
import de.uka.ilkd.key.settings.DefaultSMTSettings;
import de.uka.ilkd.key.settings.ProofIndependentSettings;
import de.uka.ilkd.key.settings.ProofSettings;
import de.uka.ilkd.key.smt.SMTProblem;
import de.uka.ilkd.key.smt.SMTRule;
import de.uka.ilkd.key.smt.SMTSolverResult;
import de.uka.ilkd.key.smt.SolverLauncher;
import de.uka.ilkd.key.smt.solvertypes.SolverType;
import de.uka.ilkd.key.smt.solvertypes.SolverTypes;
import de.uka.ilkd.key.strategy.StrategyProperties;
import de.uka.ilkd.key.util.MiscTools;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NonNull;

/**
 * Information: This class is taken from <a href="https://github.com/KeYProject/key-java-example">here</a>.
 * As far as we know, there is no documentation of how to interact with KeY other than this.
 * It is best if you leave this class unchanged. However, if you have to make changes here, make sure
 * to test them even more thoroughly than normal.
 */
public class KeYInteraction {

    private KeYInteraction() {
    }

    /**
     * Starts the KeY proof with a location and some info on inlining.
     */
    public static Proof startKeyProof(File location, boolean inlining) {
        try {
            printFile(location.getPath());
            if (!ProofSettings.isChoiceSettingInitialised()) {
                KeYEnvironment<?> env = KeYEnvironment.load(location.toPath());
                env.dispose();
            }

            /*Set TACLET options*/
            ChoiceSettings choiceSettings = ProofSettings.DEFAULT_SETTINGS.getChoiceSettings();
            Map<String, String> oldSettings = choiceSettings.getDefaultChoices();
            Map<String, String> newSettings = new HashMap<>(oldSettings);
            newSettings.putAll(MiscTools.getDefaultTacletOptions());
            newSettings.put("runtimeExceptions", "runtimeExceptions:ban");
            newSettings.put("floatRules", "floatRules:assumeStrictfp");
            choiceSettings.setDefaultChoices(newSettings);

            KeYEnvironment<?> env = KeYEnvironment.load(location.toPath());
            Proof proof = env.getLoadedProof();

            /*Set STRATEGY options*/
            StrategyProperties strategy = getStrategyProperties(inlining, proof);
            proof.getSettings().getStrategySettings().setActiveStrategyProperties(strategy);
            // Make sure that the new options are used
            int maxSteps = Integer.MAX_VALUE;
            ProofSettings.DEFAULT_SETTINGS.getStrategySettings().setMaxSteps(maxSteps);
            ProofSettings.DEFAULT_SETTINGS.getStrategySettings().setActiveStrategyProperties(strategy);
            proof.getSettings().getStrategySettings().setMaxSteps(maxSteps);
            proof.setActiveStrategy(proof.getServices().getProfile().getDefaultStrategyFactory().create(proof, strategy));
            // Start auto mode
            env.getUi().getProofControl().startAndWaitForAutoMode(proof);

            closeOpenGoalsWithFloatSolver(proof);
            // Show proof result
            try {
                Path parentDir = location.getParentFile().toPath();
                Path proofLocation = parentDir.resolve(location.getName().split("\\.")[0] + ".proof");
                ProofSaver.saveToFile(proofLocation, proof);
            } catch (IOException e) {
                e.printStackTrace();
            }

            return proof;

        } catch (ProblemLoaderException e) {
            e.printStackTrace();
        }
        return null;
    }

    private static void closeOpenGoalsWithFloatSolver(Proof proof) {
        if (proof.closed()) {
            return;
        }
        SolverType z3fp = SolverTypes
            .getSolverTypes().stream()
            .filter(t -> t.getName().equals("Z3_FP"))
            .findFirst().orElse(null);
        if (z3fp == null || !z3fp.isInstalled(true)) {
            System.err.println("Z3_FP solver not available: is the 'z3' binary on the PATH?");
            return;
        }
        for (Goal goal : proof.openGoals()) {
            try {
                DefaultSMTSettings settings = new DefaultSMTSettings(
                    proof.getSettings().getSMTSettings(),
                    ProofIndependentSettings.DEFAULT_INSTANCE.getSMTSettings(),
                    proof.getSettings().getNewSMTSettings(), proof);
                SMTProblem problem = new SMTProblem(goal);
                // A SolverLauncher must not be reused, so one is created per goal
                new SolverLauncher(settings).launch(List.of(z3fp), List.of(problem), proof.getServices());
                SMTSolverResult result = problem.getFinalResult();
                System.out.println("Z3_FP on goal " + goal.node().serialNr() + ": " + result);
                if (result.isValid() == SMTSolverResult.ThreeValuedTruth.VALID) {
                    IBuiltInRuleApp app = SMTRule.INSTANCE.createApp("Z3_FP");
                    app = app.tryToInstantiate(goal);
                    goal.apply(app);
                }
            } catch (RuntimeException e) {
                System.err.println("Z3_FP failed on goal " + goal.node().serialNr() + ": " + e.getMessage());
            }
        }
    }

    private static @NonNull StrategyProperties getStrategyProperties(boolean inlining, Proof proof) {
        StrategyProperties strategy = proof.getSettings().getStrategySettings().getActiveStrategyProperties();
        strategy.setProperty(StrategyProperties.METHOD_OPTIONS_KEY,
            inlining ? StrategyProperties.METHOD_EXPAND : StrategyProperties.METHOD_CONTRACT);
        strategy.setProperty(StrategyProperties.LOOP_OPTIONS_KEY, StrategyProperties.LOOP_INVARIANT);
        strategy.setProperty(StrategyProperties.DEP_OPTIONS_KEY, StrategyProperties.DEP_ON);
        strategy.setProperty(StrategyProperties.QUERY_OPTIONS_KEY, StrategyProperties.QUERY_RESTRICTED);
        strategy.setProperty(StrategyProperties.NON_LIN_ARITH_OPTIONS_KEY, StrategyProperties.NON_LIN_ARITH_DEF_OPS);
        strategy.setProperty(StrategyProperties.STOPMODE_OPTIONS_KEY, StrategyProperties.STOPMODE_NONCLOSE);
        return strategy;
    }

    private static void printFile(String filePath) {
        try {
            // Reads the whole file into a single String
            String content = Files.readString(Path.of(filePath));
            System.out.println(content);
        } catch (IOException e) {
            System.err.println("An error occurred reading the file: " + e.getMessage());
        }
    }

}
