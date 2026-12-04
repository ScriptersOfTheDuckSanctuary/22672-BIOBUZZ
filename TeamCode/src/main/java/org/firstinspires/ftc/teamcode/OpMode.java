package org.firstinspires.ftc.teamcode;

import com.qualcomm.hardware.rev.RevHubOrientationOnRobot;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
//import com.qualcomm.robotcore.hardware.CRServo;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.hardware.IMU;

import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit;

@TeleOp(name = "Teleop", group = "BIOBUZZ")
public class OpMode extends LinearOpMode {

    // Hardware
    DcMotor motorFL;
    DcMotor motorFR;
    DcMotor motorBL;
    DcMotor motorBR;
    static DcMotor intake;
    static DcMotor shooter;
    IMU imu;

    //AprilTagProcessor aprilTag;
    //VisionPortal visionPortal;

    // Subsystems
    DriveSubsystem drive;
    //IntakeSubsystem intakeSystem;
    //ShooterSubsystem shooterSystem;

    @Override
    public void runOpMode() {

        // ---------------------------
        // Hardware Mapping
        // ---------------------------
        motorFL = hardwareMap.get(DcMotor.class, "motorFL");
        motorFR = hardwareMap.get(DcMotor.class, "motorFR");
        motorBL = hardwareMap.get(DcMotor.class, "motorBL");
        motorBR = hardwareMap.get(DcMotor.class, "motorBR");
        intake = hardwareMap.get(DcMotor.class, "intake");
        shooter = hardwareMap.get(DcMotor.class, "shooter");

        motorFL.setDirection(DcMotor.Direction.REVERSE);
        motorFR.setDirection(DcMotor.Direction.FORWARD);
        motorBL.setDirection(DcMotor.Direction.REVERSE);
        motorBR.setDirection(DcMotor.Direction.FORWARD);

        motorFL.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        motorFR.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        motorBL.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        motorBR.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        //shooterL.setDirection(DcMotor.Direction.REVERSE);
        //shooterR.setDirection(DcMotor.Direction.FORWARD);

        // ---------------------------
        // IMU Initialization
        // ---------------------------
        RevHubOrientationOnRobot.LogoFacingDirection logoDirection = RevHubOrientationOnRobot.LogoFacingDirection.UP;
        RevHubOrientationOnRobot.UsbFacingDirection usbDirection = RevHubOrientationOnRobot.UsbFacingDirection.LEFT;

        imu = hardwareMap.get(IMU.class, "imu");
        IMU.Parameters parameters = new IMU.Parameters(
                new RevHubOrientationOnRobot(logoDirection, usbDirection)
        );
        imu.initialize(parameters);

        // ---------------------------
        // Initialize Subsystems
        // ---------------------------
        drive = new DriveSubsystem(motorFL, motorFR, motorBL, motorBR, imu);
        //intakeSystem = new IntakeSubsystem(intake);
        //shooterSystem = new ShooterSubsystem(shooterL, shooterR);

        telemetry.addData("Status", "Initialized");
        telemetry.addData("Hub Orientation", "Logo: %s, USB: %s", logoDirection, usbDirection);
        telemetry.update();

        waitForStart();

        if (opModeIsActive()) {
            imu.resetYaw();
        }

        boolean previousA = false;
        boolean previousX = false;
        boolean previousX2 = false;
        boolean isTank = false;
        boolean isStickP2 = true;

        while (opModeIsActive()) {

            // Reset IMU heading when button A or Options is pressed
            boolean currentA = gamepad1.a || gamepad1.options;
            if (currentA && !previousA) {
                imu.resetYaw();
            }
            previousA = currentA;

            // Toggle Tank Drive mode when button X is pressed
            boolean currentX = gamepad1.x;
            if (currentX && !previousX) {
                isTank = !isTank;
            }
            previousX = currentX;

            // Toggle between using triggers and bumpers and the joysticks
            boolean currentX2 = gamepad2.x;
            if (currentX2 && !previousX2) {
                isStickP2 = !isStickP2;
            }
            previousX2 = currentX2;

            if (isTank) {
                // Tank Drive Mode (Left stick Y = left side, Right stick Y = right side)
                double leftPower = -applyDeadzone(gamepad1.left_stick_y);
                double rightPower = -applyDeadzone(gamepad1.right_stick_y);
                drive.driveTank(leftPower, rightPower);
            } else {
                // Mecanum Drive Mode (Field-centric by default, hold left_bumper for robot-centric)
                double y = -applyDeadzone(gamepad1.left_stick_y);
                double x = applyDeadzone(gamepad1.left_stick_x);
                double rotation = applyDeadzone(gamepad1.right_stick_x) * 0.5;

                boolean robotCentric = gamepad1.left_bumper;
                drive.drive(y, x, rotation, gamepad1, robotCentric);
            }

            // Intake & Shooter
            intakeSystem.handleIntake(gamepad2, isStickP2);
            shooterSystem.handleShooter(gamepad2, isStickP2);

            // Telemetry
            telemetry.addData("Heading (deg)", "%.2f", imu.getRobotYawPitchRollAngles().getYaw(AngleUnit.DEGREES));
            telemetry.addData("Drive Mode", isTank ? "Tank Drive" : (gamepad1.left_bumper ? "Robot-Centric Mecanum" : "Field-Centric Mecanum"));
            telemetry.addData("Intake and Shooter Mode", isStickP2 ? "Stick Mode" : "Trigger Mode");
            telemetry.update();
        }

        //if (visionPortal != null) visionPortal.close();
    }

    // ---------------------------
    // Deadzone Helper
    // ---------------------------
    private double applyDeadzone(double value) {
        return Math.abs(value) > 0.1 ? value : 0;
    }

    // ======================================================
    //  =================== SUBSYSTEMS =====================
    // ======================================================

    private static class DriveSubsystem {
        DcMotor motorFL, motorFR, motorBL, motorBR;
        IMU imu;

        public DriveSubsystem(DcMotor fl, DcMotor fr, DcMotor bl, DcMotor br, IMU imu) {
            this.motorFL = fl;
            this.motorFR = fr;
            this.motorBL = bl;
            this.motorBR = br;
            this.imu = imu;
        }

        public void drive(double y, double x, double rotation, Gamepad gamepad, boolean robotCentric) {
            double rotX = x;
            double rotY = y;

            if (!robotCentric && imu != null) {
                double heading = -imu.getRobotYawPitchRollAngles().getYaw(AngleUnit.RADIANS);
                rotX = x * Math.cos(heading) - y * Math.sin(heading);
                rotY = x * Math.sin(heading) + y * Math.cos(heading);
            }

            double fl = rotY + rotX + rotation;
            double fr = rotY - rotX - rotation;
            double bl = rotY - rotX + rotation;
            double br = rotY + rotX - rotation;

            // D-pad overrides
            if (gamepad.dpad_left) { fl = -1; fr = 1; bl = 1; br = -1; }
            else if (gamepad.dpad_right) { fl = 1; fr = -1; bl = -1; br = 1; }
            else if (gamepad.dpad_up) { fl = fr = bl = br = 1; }
            else if (gamepad.dpad_down) { fl = fr = bl = br = -1; }

            double max = Math.max(1.0, Math.max(Math.abs(fl),
                    Math.max(Math.abs(fr), Math.max(Math.abs(bl), Math.abs(br)))));

            motorFL.setPower(fl / max);
            motorFR.setPower(fr / max);
            motorBL.setPower(bl / max);
            motorBR.setPower(br / max);
        }

        public void driveTank(double leftPower, double rightPower) {
            double max = Math.max(1.0, Math.max(Math.abs(leftPower), Math.abs(rightPower)));
            motorFL.setPower(leftPower / max);
            motorBL.setPower(leftPower / max);
            motorFR.setPower(rightPower / max);
            motorBR.setPower(rightPower / max);
        }
    }

    private static class intakeSystem {

        public static void handleIntake(Gamepad gamepad, boolean isStickP2) {
            double power;

            if (isStickP2) {
                power = gamepad.left_stick_y;
            } else {
                power = gamepad.left_trigger;

                if (gamepad.left_bumper) {
                    power = -power;
                }
            }

            intake.setPower(power);
        }
    }


    private static class shooterSystem {

        public static void handleShooter(Gamepad gamepad, boolean isStickP2) {

            double power;

            if (isStickP2) {
                power = gamepad.right_stick_y;
            } else {
                power = gamepad.right_trigger;

                if (gamepad.right_bumper) {
                    power = -power;
                }
            }

            shooter.setPower(power);
        }
    }
}