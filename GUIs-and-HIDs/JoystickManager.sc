JoystickControl {
	const stringWidth = 100;
	var <name, <val, <isSoloed = false;

	gui {
		var solo = Button()
		.states_([
			["S",Color.black,Color.gray],
			["S",Color.black,Color.yellow]
		]).action_({
			arg but;
			isSoloed = but.value.asBoolean;
		})
		.fixedWidth_(20)
		.value_(isSoloed.asInteger);

		^HLayout(this.prgui,solo);
	}
}

JoystickHandle : JoystickControl {
	var slider, spec;

	*new {
		arg name, min = 0, max = 1;
		^super.new.init(name, min, max);
	}

	init {
		arg name_, min = 0, max = 1;
		spec = ControlSpec(min,max);
		name = name_;
		slider = Slider().acceptsMouse_(false).orientation_(\horizontal);
	}

	process {
		arg args;
		val = spec.unmap(args[0]);
		defer{ slider.value_(val) };
		^val;
	}

	prgui {
		^HLayout(StaticText().string_(name).fixedWidth_(stringWidth),slider)
	}
}

JoystickButton : JoystickControl {
	var button;

	*new {
		arg name;
		^super.new.init(name);
	}

	init {
		arg name_;
		button = Button().states_(
			[["",Color.gray,Color.gray],["",Color.green,Color.green]]
		);
		name = name_;
	}

	process {
		arg args;
		val = args[1];
		defer{ button.value_(val) };
		^val;
	}

	prgui {
		^HLayout(StaticText().string_(name).fixedWidth_(stringWidth),button);
	}
}

JoystickManager {
	classvar intToControl;
	var func;

	*initClass {
		intToControl = OrderedIdentityDictionary.new;
		intToControl[48] = JoystickHandle(\x);
		intToControl[49] = JoystickHandle(\y,1,0);
		intToControl[53] = JoystickHandle(\twist);
		intToControl[57] = JoystickHandle(\thumbJoystick);
		intToControl[1] = JoystickButton(\trigger);
		intToControl[54] = JoystickHandle(\fader,1,0);
		intToControl[2] = JoystickButton(\thumbButton);
		intToControl[3] = JoystickButton(\button3);
		intToControl[4] = JoystickButton(\button4);
		intToControl[5] = JoystickButton(\button5);
		intToControl[6] = JoystickButton(\button6);
		intToControl[7] = JoystickButton(\button7);
		intToControl[8] = JoystickButton(\button8);
		intToControl[9] = JoystickButton(\button9);
		intToControl[10] = JoystickButton(\button10);
		intToControl[11] = JoystickButton(\button11);
		intToControl[12] = JoystickButton(\button12);
	}

	*new {
		arg makeGui = true;
		^super.new.init(makeGui);
	}

	process {
		arg control, args;

		HIDManager.dataFromHID(
			"joystick/%".format(control.name).asSymbol,
			control.process(args),
			HIDManager.cc // typeOfMessage as CC should work properly
		);

	}

	startHIDListener {
		arg makeGui;
		HID.open(1133,49685);
		func = HIDFunc.device({
			arg ...args;
			var nSoloed = intToControl.collect{arg c; c.isSoloed.asInteger }.asArray.sum;

			if( nSoloed == 0 ){
				var control = intToControl[args[2]];
				this.process(control,args)
			}{
				var control = intToControl[args[2]];
				if( control.isSoloed ){
					this.process(control,args);
				}
			}

		},deviceName:"Extreme 3D pro");

		if(makeGui){ this.makeGui };
	}

	init {
		arg makeGui;
		HID.findAvailable;
		if(HID.findBy(1133,49685).size > 0){
			this.startHIDListener(makeGui);
		}{
			"Joystick not found".warn;
		}
	}

	makeGui {
		var win = Window();
		win.layout = VLayout(*intToControl.collect{arg cont; cont.gui }.asArray);
		win.front;
	}
}

